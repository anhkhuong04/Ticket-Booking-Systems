package com.lak.moviebooking.showtime.api;

import com.lak.moviebooking.catalog.application.MovieCatalogQuery;
import com.lak.moviebooking.catalog.application.MovieSearchCriteria;
import com.lak.moviebooking.catalog.application.MovieSummary;
import com.lak.moviebooking.catalog.application.CatalogPage;
import com.lak.moviebooking.authorization.application.CinemaScopeAuthorizer;
import com.lak.moviebooking.common.security.AuthenticatedPrincipal;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** Scheduling reads use the Catalog application port, without exposing catalog administration. */
@RestController
@Validated
@RequestMapping("/api/admin/showtimes/movies")
public class ShowtimeMovieOptionsController {
    private final MovieCatalogQuery movies;
    private final CinemaScopeAuthorizer scope;
    public ShowtimeMovieOptionsController(MovieCatalogQuery movies,CinemaScopeAuthorizer scope){this.movies=movies;this.scope=scope;}
    @GetMapping public CatalogPage<MovieSummary> movies(@AuthenticationPrincipal AuthenticatedPrincipal actor,
            @RequestParam(defaultValue="0") @Min(0) @Max(1000000) int page,
            @RequestParam(defaultValue="100") @Min(1) @Max(100) int size) {
        scope.accessibleCinemaIds(actor);
        return movies.findMovies(new MovieSearchCriteria(null,null,null,page,size));
    }
}
