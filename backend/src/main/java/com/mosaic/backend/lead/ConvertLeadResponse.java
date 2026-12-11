package com.mosaic.backend.lead;

import com.mosaic.backend.customer.CustomerResponse;

public record ConvertLeadResponse(CustomerResponse customer, LeadResponse lead) {}