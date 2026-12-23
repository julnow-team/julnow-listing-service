package com.julnow.listing.model.dto.request.listing;

import com.julnow.listing.common.SearchText;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record ContactRequest(
        @Size(max = 100) String name,
        @Size(max = 60) String phone,
        @Email @Size(max = 150) String email,
        @Size(max = 150) String telegram) {

    public ContactRequest {
        name = SearchText.clean(name);
        phone = SearchText.clean(phone);
        email = SearchText.clean(email);
        telegram = SearchText.clean(telegram);
    }
}
