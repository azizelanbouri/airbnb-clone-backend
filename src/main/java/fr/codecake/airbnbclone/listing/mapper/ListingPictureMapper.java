package fr.codecake.airbnbclone.listing.mapper;

import fr.codecake.airbnbclone.listing.application.dto.sub.PictureDTO;
import fr.codecake.airbnbclone.listing.domain.ListingPicture;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Set;

@Mapper(componentModel = "spring")
public interface ListingPictureMapper {

    Logger logger = LoggerFactory.getLogger(ListingPictureMapper.class);

    Set<ListingPicture> pictureDTOsToListingPictures(List<PictureDTO> pictureDTOs);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "listing", ignore = true)
    @Mapping(target = "createdDate", ignore = true)
    @Mapping(target = "lastModifiedDate", ignore = true)
    @Mapping(target = "cover", source = "isCover")
    ListingPicture pictureDTOToListingPicture(PictureDTO pictureDTO);

    List<PictureDTO> listingPictureToPictureDTO(List<ListingPicture> listingPictures);

    @Mapping(target = "isCover", source = "cover")
    PictureDTO convertToPictureDTO(ListingPicture listingPicture);

    @Named("extract-cover")
    default PictureDTO extractCover(Set<ListingPicture> pictures) {
        try {
            if (pictures == null || pictures.isEmpty()) {
                logger.debug("No pictures found for listing, returning null for cover");
                return null; // Return null instead of trying to create invalid PictureDTO
            }

            // Find the cover picture or use the first one
            return pictures.stream()
                    .filter(picture -> picture != null && picture.isCover())
                    .findFirst()
                    .map(this::convertToPictureDTO)
                    .orElseGet(() -> {
                        // If no cover is set, use the first picture
                        return pictures.stream()
                                .filter(picture -> picture != null)
                                .findFirst()
                                .map(this::convertToPictureDTO)
                                .orElse(null); // Return null if no pictures available
                    });

        } catch (Exception e) {
            logger.warn("Error extracting cover picture: {}", e.getMessage());
            return null; // Return null on error
        }
    }
}