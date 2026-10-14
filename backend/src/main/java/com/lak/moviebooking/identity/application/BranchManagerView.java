package com.lak.moviebooking.identity.application;

import java.util.UUID;

public record BranchManagerView(UUID userId, String fullName, String email, String status) { }
