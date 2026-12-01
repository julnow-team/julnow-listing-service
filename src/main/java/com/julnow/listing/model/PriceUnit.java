package com.julnow.listing.model;

// Same values as the CHECK on default_price_unit. A new unit needs a DB migration (CHECK) and this enum together
public enum PriceUnit {
    HOUR,
    DAY,
    NIGHT,
    MONTH
}
