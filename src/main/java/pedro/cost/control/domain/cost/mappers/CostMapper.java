package pedro.cost.control.domain.cost.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import pedro.cost.control.domain.cost.dtos.CostSummaryOutputDTO;
import pedro.cost.control.domain.cost.dtos.PreviewRecurrentCostsForImportOutPutDTO;
import pedro.cost.control.domain.cost.entities.Cost;

import java.util.List;

@Mapper(componentModel = "spring")
public interface CostMapper {
    @Mapping(target = "costDescriptionId", source = "costDescription.id")
    @Mapping(target = "costCategoryId", source = "costDescription.costCategory.id")
    @Mapping(target = "costCategoryName", source = "costDescription.costCategory.name")
    @Mapping(target = "moneySummary", ignore = true)
    @Mapping(target = "sharedAmount", ignore = true)
    @Mapping(target = "ownAmount", ignore = true)
    @Mapping(target = "shares", ignore = true)
    CostSummaryOutputDTO costToCostSummaryOutputDTO(Cost cost);

    @Mapping(target = "costDescriptionId", source = "costDescription.id")
    @Mapping(target = "sharedAmount", expression = "java(pedro.cost.control.domain.cost.share.services.CostShareService.sharedAmount(cost))")
    @Mapping(target = "sharesExceedAmount", expression = "java(pedro.cost.control.domain.cost.share.services.CostShareService.sharesExceedAmount(cost))")
    PreviewRecurrentCostsForImportOutPutDTO costToPreviewRecurrentCostsForImportOutPutDTO(Cost cost);

    List<PreviewRecurrentCostsForImportOutPutDTO> costToPreviewRecurrentCostsForImportOutPutDTO(List<Cost> cost);
}
