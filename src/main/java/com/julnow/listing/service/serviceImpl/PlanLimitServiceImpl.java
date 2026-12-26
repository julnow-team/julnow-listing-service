package com.julnow.listing.service.serviceImpl;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.julnow.listing.client.AuthClient;
import com.julnow.listing.common.ApiException;
import com.julnow.listing.mapper.listing.OwnerPlanMapper;
import com.julnow.listing.service.service.PlanLimitService;

@Service
public class PlanLimitServiceImpl implements PlanLimitService {

    private final OwnerPlanMapper ownerPlanMapper;
    private final AuthClient authClient;

    public PlanLimitServiceImpl(OwnerPlanMapper ownerPlanMapper, AuthClient authClient) {
        this.ownerPlanMapper = ownerPlanMapper;
        this.authClient = authClient;
    }

    @Override
    public void lockOwner(Long ownerId) {
        ownerPlanMapper.lockOwner(ownerId);
    }

    @Override
    public void check(Long ownerId) {
        int limit = authClient.getPlan(ownerId).listingLimit();
        if (limit == 0) {
            throw new ApiException(HttpStatus.FORBIDDEN, "PLAN_REQUIRED", "A running plan is required");
        }
        if (ownerPlanMapper.countActive(ownerId) >= limit) {
            throw new ApiException(HttpStatus.CONFLICT, "LISTING_LIMIT",
                    "The plan allows at most " + limit + " active listings");
        }
    }
}
