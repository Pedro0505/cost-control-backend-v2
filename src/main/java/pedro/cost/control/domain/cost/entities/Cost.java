package pedro.cost.control.domain.cost.entities;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import pedro.cost.control.domain.balance.entities.MonthlyBalance;
import pedro.cost.control.domain.contract.entities.EmploymentContract;
import pedro.cost.control.domain.cost.enums.CostCalculationType;
import pedro.cost.control.domain.cost.share.entities.CostShare;
import pedro.cost.control.domain.user.entities.User;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Builder
@Table(name = "cost")
public class Cost {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal amount;

    @Column(name = "percentage", precision = 5, scale = 2, nullable = false)
    private BigDecimal percentage;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_type", nullable = false)
    private CostCalculationType calculationType;

    /**
     * Cópia do nome de {@link #costDescription}, mantida sincronizada pelo {@code CostDescriptionService}.
     */
    @Column(name = "description", nullable = false)
    private String description;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cost_description_id")
    private CostDescription costDescription;

    @Column(name = "paid", nullable = false)
    private Boolean paid = false;

    @Column(name = "is_recurrent", nullable = false)
    private Boolean recurrent;

    @ManyToOne
    @JoinColumn(name = "monthly_balance_id", nullable = false)
    private MonthlyBalance monthlyBalance;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "archived_contract_id")
    private EmploymentContract archivedWithContract;

    /**
     * Partes deste custo que pertencem a outras pessoas. {@link #amount} continua sendo o total pago pelo usuário.
     */
    @Builder.Default
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "cost", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CostShare> shares = new ArrayList<>();
}