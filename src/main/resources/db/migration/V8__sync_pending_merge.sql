create table sync_pending_merge (
    user_id bigint not null,
    created_at datetime(6) not null,
    payload longtext not null,
    primary key (user_id)
) engine=InnoDB;

alter table sync_pending_merge
    add constraint fk_sync_pending_merge_user foreign key (user_id) references users (id);
