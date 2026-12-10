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
    @Mapping(target = "moneySummary", ignore = true)
    CostSummaryOutputDTO costToCostSummaryOutputDTO(Cost cost);

    @Mapping(target = "costDescriptionId", source = "costDescription.id")
    PreviewRecurrentCostsForImportOutPutDTO costToPreviewRecurrentCostsForImportOutPutDTO(Cost cost);

    List<PreviewRecurrentCostsForImportOutPutDTO> costToPreviewRecurrentCostsForImportOutPutDTO(List<Cost> cost);
}
