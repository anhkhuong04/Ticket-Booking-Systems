package com.lak.moviebooking.voucher.application;

import java.util.UUID;

public interface VoucherAdministration {
    VoucherSearchResult search(VoucherSearchCriteria criteria);
    VoucherAdminView find(UUID id);
    VoucherAdminView create(UUID actorId, VoucherWriteCommand command);
    VoucherAdminView update(UUID actorId, UUID id, VoucherWriteCommand command);
    VoucherAdminView setStatus(UUID actorId, UUID id, long version, String status);
}
