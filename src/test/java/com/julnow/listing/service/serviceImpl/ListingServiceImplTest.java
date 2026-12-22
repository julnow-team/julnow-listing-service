package com.julnow.listing.service.serviceImpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.julnow.listing.mapper.listing.ListingMapper;
import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.ListingSummaryResponse;

// No database: the mapper is a mock
class ListingServiceImplTest {

    private ListingMapper listingMapper;
    private ListingServiceImpl listingService;

    @BeforeEach
    void setUp() {
        listingMapper = mock(ListingMapper.class);
        listingService = new ListingServiceImpl(listingMapper);
    }

    @Test
    void totalPagesIsRoundedUp() {
        when(listingMapper.countActive(null, null, null)).thenReturn(21L);

        PageResponse<ListingSummaryResponse> result = listingService.findActive(null, null, null, 1, 10);

        assertEquals(1, result.page());
        assertEquals(10, result.size());
        assertEquals(21, result.totalItems());
        assertEquals(3, result.totalPages());
        verify(listingMapper).findActive(null, null, null, 10, 10);
    }

    @Test
    void nothingFoundIsZeroPages() {
        PageResponse<ListingSummaryResponse> result = listingService.findActive(null, null, null, 0, 10);

        assertEquals(List.of(), result.items());
        assertEquals(0, result.totalPages());
    }

    @Test
    void emptyFiltersAreSkipped() {
        listingService.findActive("", " ", "  ", 0, 10);

        verify(listingMapper).findActive(null, null, null, 10, 0);
    }

    @Test
    void keywordIsTrimmedAndEscaped() {
        listingService.findActive("RENTAL", "ROOM", " 50%_a\\b ", 0, 10);

        verify(listingMapper).findActive("RENTAL", "ROOM", "50\\%\\_a\\\\b", 10, 0);
        verify(listingMapper).countActive("RENTAL", "ROOM", "50\\%\\_a\\\\b");
    }

    @Test
    void bigPageDoesNotOverflow() {
        listingService.findActive(null, null, null, Integer.MAX_VALUE, 50);

        verify(listingMapper).findActive(null, null, null, 50, 107374182350L);
    }
}
