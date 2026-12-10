package pedro.cost.control.domain.contract.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.domain.contract.dtos.PjContractInputCreateDTO;
import pedro.cost.control.domain.contract.entities.EmploymentContractPj;
import pedro.cost.control.domain.user.entities.User;

@Service
@RequiredArgsConstructor
public class EmploymentContractPjService {

    public EmploymentContractPj createEmploymentContractPjObject(PjContractInputCreateDTO pjContractInputCreateDTO, User user) {
        EmploymentContractPj employmentContractPj = new EmploymentContractPj();

        employmentContractPj.setHourlyRate(pjContractInputCreateDTO.getHourlyRate());
        employmentContractPj.setInitDate(pjContractInputCreateDTO.getContractInitDate());
        employmentContractPj.setEndDate(pjContractInputCreateDTO.getContractEndDate());
        employmentContractPj.setUser(user);

        return employmentContractPj;
    }
}
