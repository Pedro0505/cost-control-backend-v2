create table sync_device (
    id bigint not null auto_increment,
    user_id bigint not null,
    name varchar(100) not null,
    token_hash varchar(64) not null,
    created_at datetime(6) not null,
    last_seen_at datetime(6),
    primary key (id)
) engine=InnoDB;

alter table sync_device
    add constraint uk_sync_device_token_hash unique (token_hash);

alter table sync_device
    add constraint fk_sync_device_user foreign key (user_id) references users (id);
