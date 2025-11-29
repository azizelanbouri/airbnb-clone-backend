package fr.codecake.airbnbclone.listing.repository;

import fr.codecake.airbnbclone.listing.domain.BookingCategory;
import fr.codecake.airbnbclone.listing.domain.Listing;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ListingRepository extends JpaRepository<Listing, Long> {

    @EntityGraph(attributePaths = {"pictures"})
    @Query("SELECT l FROM Listing l WHERE l.landlordPublicId = :landlordPublicId")
    List<Listing> findAllByLandlordPublicId(@Param("landlordPublicId") UUID landlordPublicId);

    long deleteByPublicIdAndLandlordPublicId(UUID publicId, UUID landlordPublicId);

    @EntityGraph(attributePaths = {"pictures"})
    @Query("SELECT l FROM Listing l WHERE l.bookingCategory = :bookingCategory")
    Page<Listing> findAllByBookingCategory(Pageable pageable, @Param("bookingCategory") BookingCategory bookingCategory);

    @EntityGraph(attributePaths = {"pictures"})
    @Override
    Page<Listing> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"pictures"})
    Optional<Listing> findByPublicId(UUID publicId);

    @EntityGraph(attributePaths = {"pictures"})
    List<Listing> findAllByPublicIdIn(List<UUID> allListingPublicIDs);

    @EntityGraph(attributePaths = {"pictures"})
    Optional<Listing> findOneByPublicIdAndLandlordPublicId(UUID listingPublicId, UUID landlordPublicId);

    @EntityGraph(attributePaths = {"pictures"})
    @Query("SELECT l FROM Listing l WHERE l.location = :location AND l.bathrooms = :bathrooms AND l.bedrooms = :bedrooms AND l.guests = :guests AND l.beds = :beds")
    Page<Listing> findAllByLocationAndBathroomsAndBedroomsAndGuestsAndBeds(
            Pageable pageable,
            @Param("location") String location,
            @Param("bathrooms") int bathrooms,
            @Param("bedrooms") int bedrooms,
            @Param("guests") int guests,
            @Param("beds") int beds
    );
}