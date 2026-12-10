alter table employment_contract
    add column deleted_at datetime(6);

alter table income
    add column manual_amount bit;

alter table cost
    add column archived_contract_id bigint;

alter table cost
    add constraint fk_cost_archived_contract foreign key (archived_contract_id) references employment_contract (id);
