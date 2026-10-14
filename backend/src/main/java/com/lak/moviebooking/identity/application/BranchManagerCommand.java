package com.lak.moviebooking.identity.application;

public record BranchManagerCommand(String fullName, String email, String password) {
    @Override public String toString() { return "BranchManagerCommand[redacted]"; }
}
