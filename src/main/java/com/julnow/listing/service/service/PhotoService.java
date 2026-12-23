package com.julnow.listing.service.service;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import com.julnow.listing.model.dto.request.listing.PhotoOrderRequest;
import com.julnow.listing.model.dto.response.listing.MyListingPhotoResponse;

// Photos of an own listing, every change returns the whole list. Another owner's listing gives 404
// LISTING_NOT_FOUND, a REJECTED or PAUSED one 409 STATUS_INVALID
public interface PhotoService {

    // POST /api/listings/{id}/photos. 409 PHOTO_LIMIT when there are already 10
    List<MyListingPhotoResponse> add(Long ownerId, Long listingId, MultipartFile file);

    // DELETE /api/listings/{id}/photos/{photoId}
    List<MyListingPhotoResponse> delete(Long ownerId, Long listingId, Long photoId);

    // PUT /api/listings/{id}/photos/order
    List<MyListingPhotoResponse> reorder(Long ownerId, Long listingId, PhotoOrderRequest request);

    // GET /api/listings/photos/{name}, for everyone
    byte[] read(String name);
}
