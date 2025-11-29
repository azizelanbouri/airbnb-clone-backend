package fr.codecake.airbnbclone.listing.repository;

import fr.codecake.airbnbclone.listing.domain.ListingPicture;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ListingPictureRepository extends JpaRepository<ListingPicture, Long> {

    @EntityGraph(attributePaths = {"listing"})
    @Override
    Optional<ListingPicture> findById(Long id);
}