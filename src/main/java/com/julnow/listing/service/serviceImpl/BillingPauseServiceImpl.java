package com.julnow.listing.service.serviceImpl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.client.AuthClient;
import com.julnow.listing.client.OwnerPlan;
import com.julnow.listing.mapper.listing.OwnerPlanMapper;
import com.julnow.listing.service.service.BillingPauseService;

@Service
public class BillingPauseServiceImpl implements BillingPauseService {

    private static final String EXPIRED = "EXPIRED";

    private final OwnerPlanMapper ownerPlanMapper;
    private final AuthClient authClient;

    public BillingPauseServiceImpl(OwnerPlanMapper ownerPlanMapper, AuthClient authClient) {
        this.ownerPlanMapper = ownerPlanMapper;
        this.authClient = authClient;
    }

    // The plan is asked after the lock, so a late or second call does nothing wrong
    @Override
    @Transactional
    public int pause(Long ownerId) {
        ownerPlanMapper.lockOwner(ownerId);
        OwnerPlan plan = authClient.getPlan(ownerId);
        return EXPIRED.equals(plan.status()) ? ownerPlanMapper.pauseForBilling(ownerId) : 0;
    }

    @Override
    @Transactional
    public int reinstate(Long ownerId) {
        ownerPlanMapper.lockOwner(ownerId);
        int room = authClient.getPlan(ownerId).listingLimit() - ownerPlanMapper.countActive(ownerId);
        return room > 0 ? ownerPlanMapper.reinstate(ownerId, room) : 0;
    }
}
