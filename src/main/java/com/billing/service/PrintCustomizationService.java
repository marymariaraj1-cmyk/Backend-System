package com.billing.service;

import com.billing.dto.PrintCustomizationRequest;
import com.billing.entity.PrintCustomization;

public interface PrintCustomizationService {

    PrintCustomization getConfig(Long groupId);

    PrintCustomization save(Long clientId, Long groupId, String username,
                            PrintCustomizationRequest request);
}
