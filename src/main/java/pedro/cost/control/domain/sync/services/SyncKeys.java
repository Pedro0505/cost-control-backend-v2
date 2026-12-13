package pedro.cost.control.domain.sync.services;

import org.hibernate.Hibernate;
import pedro.cost.control.domain.contract.entities.EmploymentContract;
import pedro.cost.control.domain.contract.entities.EmploymentContractPj;
import pedro.cost.control.domain.contract.enums.ContractType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SyncKeys {

    public static final String FORMAT = "cost-control-sync";
    public static final int VERSION = 2;
    public static final String SOURCE = "web";

    private SyncKeys() {
    }

    public static Map<Long, String> contractKeys(List<EmploymentContract> contracts) {
        List<EmploymentContract> sorted = contracts.stream()
                .sorted(Comparator.comparing(EmploymentContract::getInitDate).thenComparing(EmploymentContract::getId))
                .toList();
        Map<String, Integer> occurrences = new HashMap<>();
        Map<Long, String> keys = new LinkedHashMap<>();

        for (EmploymentContract contract : sorted) {
            String base = contractKey(contract);
            int occurrence = occurrences.merge(base, 1, Integer::sum);
            keys.put(contract.getId(), occurrence == 1 ? base : base + "#" + occurrence);
        }

        return keys;
    }

    public static String contractKey(EmploymentContract contract) {
        return typeOf(contract).name() + ":" + contract.getInitDate();
    }

    public static ContractType typeOf(EmploymentContract contract) {
        return Hibernate.unproxy(contract) instanceof EmploymentContractPj ? ContractType.PJ : ContractType.CLT;
    }

    public static BigDecimal money(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }

    public static boolean sameMoney(BigDecimal a, BigDecimal b) {
        if (a == null || b == null) return a == b;
        return a.compareTo(b) == 0;
    }
}
