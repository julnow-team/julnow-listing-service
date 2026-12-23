package com.julnow.listing.controller;

import java.time.Duration;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.julnow.listing.model.dto.request.listing.PhotoOrderRequest;
import com.julnow.listing.model.dto.response.listing.MyListingPhotoResponse;
import com.julnow.listing.service.service.PhotoService;

import jakarta.validation.Valid;

// The owner changes the photos of an own listing, everyone can open a photo
@RestController
@RequestMapping("/api/listings")
public class PhotoController {

    private final PhotoService photoService;

    public PhotoController(PhotoService photoService) {
        this.photoService = photoService;
    }

    @PostMapping(path = "/{id:\\d+}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OWNER')")
    public List<MyListingPhotoResponse> add(@AuthenticationPrincipal Long ownerId, @PathVariable Long id,
                                            @RequestPart("file") MultipartFile file) {
        return photoService.add(ownerId, id, file);
    }

    @DeleteMapping("/{id:\\d+}/photos/{photoId:\\d+}")
    @PreAuthorize("hasRole('OWNER')")
    public List<MyListingPhotoResponse> delete(@AuthenticationPrincipal Long ownerId, @PathVariable Long id,
                                               @PathVariable Long photoId) {
        return photoService.delete(ownerId, id, photoId);
    }

    @PutMapping("/{id:\\d+}/photos/order")
    @PreAuthorize("hasRole('OWNER')")
    public List<MyListingPhotoResponse> reorder(@AuthenticationPrincipal Long ownerId, @PathVariable Long id,
                                                @Valid @RequestBody PhotoOrderRequest request) {
        return photoService.reorder(ownerId, id, request);
    }

    // Public: an image widget sends no token. A photo never changes, so it can be cached
    @GetMapping("/photos/{name}")
    public ResponseEntity<byte[]> photo(@PathVariable String name) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                .header("X-Content-Type-Options", "nosniff")
                .body(photoService.read(name));
    }
}
