package com.lak.moviebooking.cinema.api;

import static org.assertj.core.api.Assertions.assertThat;
import com.lak.moviebooking.identity.application.BranchManagerCommand;
import org.junit.jupiter.api.Test;

class CinemaRequestPrivacyTests {
    @Test void requestAndApplicationCommandDoNotExposeManagerCredentialsInDebugRendering() {
        String password="sensitive-initial-password";
        var manager=new CinemaAdministrationController.ManagerRequest("Private Name","private@example.test",password);
        var request=new CinemaAdministrationController.CreateCinemaRequest("Cinema","Address","City","Asia/Ho_Chi_Minh","ACTIVE",manager);
        assertThat(request.toString()).doesNotContain(password,"private@example.test","Private Name");
        assertThat(new BranchManagerCommand("Private Name","private@example.test",password).toString()).doesNotContain(password,"private@example.test","Private Name");
    }
}
