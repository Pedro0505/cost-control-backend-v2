package pedro.cost.control.domain.contract.dtos;

import org.hibernate.Hibernate;
import pedro.cost.control.domain.contract.entities.EmploymentContract;
import pedro.cost.control.domain.contract.entities.EmploymentContractClt;
import pedro.cost.control.domain.contract.entities.EmploymentContractPj;
import pedro.cost.control.domain.contract.enums.ContractType;

import java.math.BigDecimal;

public record ContractValues(ContractType type, BigDecimal hourlyRate, BigDecimal netSalary) {

    public static ContractValues from(EmploymentContract contract) {
        Object real = Hibernate.unproxy(contract);
        if (real instanceof EmploymentContractPj pj) {
            return new ContractValues(ContractType.PJ, pj.getHourlyRate(), null);
        }
        EmploymentContractClt clt = (EmploymentContractClt) real;
        return new ContractValues(ContractType.CLT, null, clt.getNetSalary());
    }

    public static ContractType typeOf(EmploymentContract contract) {
        return Hibernate.unproxy(contract) instanceof EmploymentContractPj ? ContractType.PJ : ContractType.CLT;
    }

    public ContractSummaryDTO toSummary() {
        return new ContractSummaryDTO(null, type.name(), hourlyRate, netSalary, null);
    }
}
