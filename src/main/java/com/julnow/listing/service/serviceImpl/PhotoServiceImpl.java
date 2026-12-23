package com.julnow.listing.service.serviceImpl;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import com.julnow.listing.common.ApiException;
import com.julnow.listing.common.PhotoImage;
import com.julnow.listing.common.PhotoStorage;
import com.julnow.listing.mapper.listing.ListingPhotoMapper;
import com.julnow.listing.mapper.listing.OwnerListingMapper;
import com.julnow.listing.model.dto.request.listing.PhotoOrderRequest;
import com.julnow.listing.model.dto.response.listing.MyListingPhotoResponse;
import com.julnow.listing.model.listing.ListingPhoto;
import com.julnow.listing.model.listing.ListingStatus;
import com.julnow.listing.service.service.PhotoService;

@Service
public class PhotoServiceImpl implements PhotoService {

    // A new listing is PENDING_REVIEW and needs its photos before the review
    private static final Set<ListingStatus> PHOTOS_EDITABLE = Set.of(
            ListingStatus.PENDING_REVIEW, ListingStatus.CHANGES_REQUESTED, ListingStatus.ACTIVE);
    private static final int MAX_PHOTOS = 10;

    private final OwnerListingMapper ownerListingMapper;
    private final ListingPhotoMapper listingPhotoMapper;
    private final PhotoStorage photoStorage;
    private final TransactionTemplate transactionTemplate;

    public PhotoServiceImpl(OwnerListingMapper ownerListingMapper, ListingPhotoMapper listingPhotoMapper,
                            PhotoStorage photoStorage, TransactionTemplate transactionTemplate) {
        this.ownerListingMapper = ownerListingMapper;
        this.listingPhotoMapper = listingPhotoMapper;
        this.photoStorage = photoStorage;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public List<MyListingPhotoResponse> add(Long ownerId, Long listingId, MultipartFile file) {
        // Checked first without a transaction: the image work is slow and must not hold the row
        nextSortOrder(ownerId, listingId);
        byte[] jpeg = PhotoImage.toJpeg(bytesOf(file));

        return transactionTemplate.execute(status -> {
            int sortOrder = nextSortOrder(ownerId, listingId);
            String url = photoStorage.save(jpeg);
            deleteFileOnRollback(url);
            listingPhotoMapper.insert(listingId, url, sha256(jpeg), sortOrder);
            return loadPhotos(listingId);
        });
    }

    @Override
    @Transactional
    public List<MyListingPhotoResponse> delete(Long ownerId, Long listingId, Long photoId) {
        lockEditable(ownerId, listingId);
        List<ListingPhoto> photos = new ArrayList<>(listingPhotoMapper.findAll(listingId));
        ListingPhoto photo = photos.stream()
                .filter(item -> item.getId().equals(photoId))
                .findFirst()
                .orElseThrow(PhotoServiceImpl::photoNotFound);

        listingPhotoMapper.delete(photoId);
        deleteFileAfterCommit(photo.getUrl());

        // Close the gap from the front, so two photos never have the same place
        photos.remove(photo);
        for (int i = 0; i < photos.size(); i++) {
            if (photos.get(i).getSortOrder() != i) {
                listingPhotoMapper.updateSortOrder(photos.get(i).getId(), i);
            }
        }
        return loadPhotos(listingId);
    }

    @Override
    @Transactional
    public List<MyListingPhotoResponse> reorder(Long ownerId, Long listingId, PhotoOrderRequest request) {
        lockEditable(ownerId, listingId);
        List<Long> photoIds = request.photoIds();
        Map<Long, ListingPhoto> photos = listingPhotoMapper.findAll(listingId).stream()
                .collect(Collectors.toMap(ListingPhoto::getId, Function.identity()));
        if (photoIds.size() != photos.size() || !photos.keySet().equals(Set.copyOf(photoIds))) {
            throw invalid("photoIds: must be all photos of the listing, each once");
        }

        // The database allows one photo per place at any moment, so all rows go out and come back in order
        if (!photoIds.isEmpty()) {
            listingPhotoMapper.deleteAll(listingId);
            listingPhotoMapper.insertInOrder(listingId, photoIds.stream().map(photos::get).toList());
        }
        return loadPhotos(listingId);
    }

    @Override
    public byte[] read(String name) {
        return photoStorage.read(name).orElseThrow(PhotoServiceImpl::photoNotFound);
    }

    // Inside a transaction the listing stays locked, so two uploads can't take the same place
    private int nextSortOrder(Long ownerId, Long listingId) {
        lockEditable(ownerId, listingId);
        int count = listingPhotoMapper.findAll(listingId).size();
        if (count >= MAX_PHOTOS) {
            throw new ApiException(HttpStatus.CONFLICT, "PHOTO_LIMIT", "A listing can have at most 10 photos");
        }
        return count;
    }

    private void lockEditable(Long ownerId, Long listingId) {
        ListingStatus status = ownerListingMapper.lockStatus(listingId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND", "Listing not found"));
        if (!PHOTOS_EDITABLE.contains(status)) {
            throw new ApiException(HttpStatus.CONFLICT, "STATUS_INVALID",
                    "This action is not allowed for the current status");
        }
    }

    private List<MyListingPhotoResponse> loadPhotos(Long listingId) {
        return listingPhotoMapper.findAll(listingId).stream()
                .map(MyListingPhotoResponse::of)
                .toList();
    }

    private void deleteFileOnRollback(String url) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    photoStorage.delete(url);
                }
            }
        });
    }

    private void deleteFileAfterCommit(String url) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                photoStorage.delete(url);
            }
        });
    }

    private static byte[] bytesOf(MultipartFile file) {
        if (file.isEmpty()) {
            throw invalid("file: is required");
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the upload", e);
        }
    }

    // The admin page finds duplicate photos with it
    private static String sha256(byte[] jpeg) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(jpeg));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ApiException photoNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "PHOTO_NOT_FOUND", "Photo not found");
    }

    private static ApiException invalid(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", detail);
    }
}
