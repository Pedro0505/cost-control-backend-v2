package pedro.cost.control.domain.cost.factories;

import org.springframework.stereotype.Component;
import pedro.cost.control.domain.cost.contexts.CostCreationContext;
import pedro.cost.control.domain.cost.dtos.CreateCostInputDTO;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.entities.CostDescription;
import pedro.cost.control.domain.user.entities.User;

@Component
public class CostFactory {

    public Cost create(CostCreationContext context, CostDescription costDescription, User user) {
        CreateCostInputDTO input = context.getInput();

        return Cost.builder()
                .amount(context.getAmount())
                .percentage(input.getPercentage())
                .calculationType(input.getCalculationType())
                .costDescription(costDescription)
                .description(costDescription.getName())
                .recurrent(input.getRecurrent())
                .monthlyBalance(context.getMonthlyBalance())
                .paid(input.getPaid())
                .paymentDate(input.getPaymentDate())
                .user(user)
                .build();
    }
}
