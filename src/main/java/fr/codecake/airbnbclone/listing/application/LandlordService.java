
package fr.codecake.airbnbclone.listing.application;

import fr.codecake.airbnbclone.listing.application.dto.CreatedListingDTO;
import fr.codecake.airbnbclone.listing.application.dto.DisplayCardListingDTO;
import fr.codecake.airbnbclone.listing.application.dto.ListingCreateBookingDTO;
import fr.codecake.airbnbclone.listing.application.dto.SaveListingDTO;
import fr.codecake.airbnbclone.listing.domain.Listing;
import fr.codecake.airbnbclone.listing.mapper.ListingMapper;
import fr.codecake.airbnbclone.listing.repository.ListingRepository;
import fr.codecake.airbnbclone.sharedkernel.service.State;
import fr.codecake.airbnbclone.user.application.Auth0Service;
import fr.codecake.airbnbclone.user.application.UserService;
import fr.codecake.airbnbclone.user.application.dto.ReadUserDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class LandlordService {

    private static final Logger logger = LoggerFactory.getLogger(LandlordService.class);

    private final ListingRepository listingRepository;
    private final ListingMapper listingMapper;
    private final UserService userService;
    private final Auth0Service auth0Service;
    private final PictureService pictureService;

    public LandlordService(ListingRepository listingRepository, ListingMapper listingMapper,
                           UserService userService, Auth0Service auth0Service, PictureService pictureService) {
        this.listingRepository = listingRepository;
        this.listingMapper = listingMapper;
        this.userService = userService;
        this.auth0Service = auth0Service;
        this.pictureService = pictureService;
    }

    @Transactional
    public CreatedListingDTO create(SaveListingDTO saveListingDTO) {
        try {
            logger.info("Starting listing creation process");

            // Validate input
            if (saveListingDTO == null) {
                throw new IllegalArgumentException("SaveListingDTO cannot be null");
            }

            // Get authenticated user with validation
            ReadUserDTO userConnected = userService.getAuthenticatedUserFromSecurityContext();
            if (userConnected == null || userConnected.publicId() == null) {
                throw new SecurityException("User not properly authenticated");
            }

            logger.debug("Creating listing for user: {}", userConnected.publicId());

            // Map and save listing
            Listing newListing = listingMapper.saveListingDTOToListing(saveListingDTO);
            newListing.setLandlordPublicId(userConnected.publicId());

            Listing savedListing = listingRepository.saveAndFlush(newListing);
            logger.info("Listing saved successfully with publicId: {}", savedListing.getPublicId());

            // Save pictures with error handling
            try {
                if (saveListingDTO.getPictures() != null && !saveListingDTO.getPictures().isEmpty()) {
                    pictureService.saveAll(saveListingDTO.getPictures(), savedListing);
                    logger.debug("Successfully saved {} pictures for listing", saveListingDTO.getPictures().size());
                } else {
                    logger.warn("No pictures provided for listing creation");
                }
            } catch (Exception pictureException) {
                logger.error("Failed to save pictures for listing {}, but continuing with creation",
                        savedListing.getPublicId(), pictureException);
                // Continue without re-throwing to allow listing creation
            }

            // Assign landlord role with graceful error handling
            try {
                auth0Service.addLandlordRoleToUser(userConnected);
                logger.info("Successfully assigned landlord role to user: {}", userConnected.publicId());
            } catch (Exception auth0Exception) {
                logger.warn("Failed to assign landlord role in Auth0 for user {}, but listing was created successfully. Error: {}",
                        userConnected.publicId(), auth0Exception.getMessage());
                // Don't fail the entire operation if role assignment fails
            }

            return listingMapper.listingToCreatedListingDTO(savedListing);

        } catch (SecurityException e) {
            logger.error("Security violation during listing creation: {}", e.getMessage());
            throw new RuntimeException("User doesn't have required permissions to create listing: " + e.getMessage(), e);
        } catch (IllegalArgumentException e) {
            logger.error("Invalid input during listing creation: {}", e.getMessage());
            throw new RuntimeException("Invalid listing data: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Unexpected error during listing creation: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to create listing: " + e.getMessage(), e);
        }
    }

    @Transactional(readOnly = true)
    public List<DisplayCardListingDTO> getAllProperties(ReadUserDTO landlord) {
        try {
            logger.debug("Fetching all properties for landlord: {}", landlord.publicId());

            if (landlord == null || landlord.publicId() == null) {
                throw new IllegalArgumentException("Landlord information is invalid");
            }

            List<Listing> properties = listingRepository.findAllByLandlordPublicId(landlord.publicId());
            logger.info("Retrieved {} properties for landlord: {}", properties.size(), landlord.publicId());

            return listingMapper.listingToDisplayCardListingDTOs(properties);

        } catch (Exception e) {
            logger.error("Error fetching properties for landlord {}: {}",
                    landlord != null ? landlord.publicId() : "unknown", e.getMessage(), e);
            throw new RuntimeException("Failed to retrieve properties: " + e.getMessage(), e);
        }
    }

    @Transactional
    public State<UUID, String> delete(UUID publicId, ReadUserDTO landlord) {
        try {
            logger.info("Attempting to delete listing: {} for landlord: {}", publicId, landlord.publicId());

            if (publicId == null) {
                throw new IllegalArgumentException("Listing publicId cannot be null");
            }
            if (landlord == null || landlord.publicId() == null) {
                throw new IllegalArgumentException("Landlord information is invalid");
            }

            long deletedSuccessfully = listingRepository.deleteByPublicIdAndLandlordPublicId(publicId, landlord.publicId());

            if (deletedSuccessfully > 0) {
                logger.info("Successfully deleted listing: {} for landlord: {}", publicId, landlord.publicId());
                return State.<UUID, String>builder().forSuccess(publicId);
            } else {
                logger.warn("Unauthorized deletion attempt for listing: {} by landlord: {}", publicId, landlord.publicId());
                return State.<UUID, String>builder().forUnauthorized("User not authorized to delete this listing");
            }

        } catch (Exception e) {
            logger.error("Error deleting listing {} for landlord {}: {}",
                    publicId, landlord.publicId(), e.getMessage(), e);
            return State.<UUID, String>builder().forError("Failed to delete listing: " + e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public Optional<ListingCreateBookingDTO> getByListingPublicId(UUID publicId) {
        try {
            logger.debug("Fetching listing for booking creation: {}", publicId);

            if (publicId == null) {
                logger.warn("Attempted to fetch listing with null publicId");
                return Optional.empty();
            }

            Optional<ListingCreateBookingDTO> result = listingRepository.findByPublicId(publicId)
                    .map(listingMapper::mapListingToListingCreateBookingDTO);

            if (result.isEmpty()) {
                logger.debug("No listing found for publicId: {}", publicId);
            } else {
                logger.debug("Successfully retrieved listing for booking: {}", publicId);
            }

            return result;

        } catch (Exception e) {
            logger.error("Error fetching listing for booking creation {}: {}", publicId, e.getMessage(), e);
            return Optional.empty();
        }
    }

    @Transactional(readOnly = true)
    public List<DisplayCardListingDTO> getCardDisplayByListingPublicId(List<UUID> allListingPublicIDs) {
        try {
            logger.debug("Fetching card displays for {} listing publicIds",
                    allListingPublicIDs != null ? allListingPublicIDs.size() : 0);

            if (allListingPublicIDs == null || allListingPublicIDs.isEmpty()) {
                logger.warn("Empty or null listing publicIds provided for card display");
                return List.of();
            }

            List<DisplayCardListingDTO> result = listingRepository.findAllByPublicIdIn(allListingPublicIDs)
                    .stream()
                    .map(listingMapper::listingToDisplayCardListingDTO)
                    .toList();

            logger.debug("Retrieved {} card displays", result.size());
            return result;

        } catch (Exception e) {
            logger.error("Error fetching card displays for listings: {}", e.getMessage(), e);
            return List.of();
        }
    }

    @Transactional(readOnly = true)
    public Optional<DisplayCardListingDTO> getByPublicIdAndLandlordPublicId(UUID listingPublicId, UUID landlordPublicId) {
        try {
            logger.debug("Fetching listing: {} for landlord: {}", listingPublicId, landlordPublicId);

            if (listingPublicId == null || landlordPublicId == null) {
                logger.warn("Invalid parameters for listing lookup - listingPublicId: {}, landlordPublicId: {}",
                        listingPublicId, landlordPublicId);
                return Optional.empty();
            }

            Optional<DisplayCardListingDTO> result = listingRepository.findOneByPublicIdAndLandlordPublicId(listingPublicId, landlordPublicId)
                    .map(listingMapper::listingToDisplayCardListingDTO);

            if (result.isEmpty()) {
                logger.debug("No listing found for publicId: {} and landlord: {}", listingPublicId, landlordPublicId);
            }

            return result;

        } catch (Exception e) {
            logger.error("Error fetching listing {} for landlord {}: {}",
                    listingPublicId, landlordPublicId, e.getMessage(), e);
            return Optional.empty();
        }
    }
}