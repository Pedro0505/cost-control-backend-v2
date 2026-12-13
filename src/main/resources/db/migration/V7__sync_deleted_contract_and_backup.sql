create table sync_deleted_contract (
    id bigint not null auto_increment,
    user_id bigint not null,
    contract_key varchar(100) not null,
    replaced_by varchar(100),
    primary key (id)
) engine=InnoDB;

alter table sync_deleted_contract
    add constraint uk_sync_deleted_contract_user_key unique (user_id, contract_key);

alter table sync_deleted_contract
    add constraint fk_sync_deleted_contract_user foreign key (user_id) references users (id);

create table sync_backup (
    id bigint not null auto_increment,
    user_id bigint not null,
    created_at datetime(6) not null,
    reason varchar(20) not null,
    month_count integer not null,
    contract_count integer not null,
    payload longtext not null,
    primary key (id)
) engine=InnoDB;

alter table sync_backup
    add constraint fk_sync_backup_user foreign key (user_id) references users (id);
