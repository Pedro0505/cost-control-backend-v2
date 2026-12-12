create table cost_category (
    id bigint not null auto_increment,
    user_id bigint not null,
    name varchar(255) not null,
    normalized_name varchar(255) not null,
    primary key (id)
) engine=InnoDB;

alter table cost_category
    add constraint uk_cost_category_user_normalized_name unique (user_id, normalized_name);

alter table cost_category
    add constraint fk_cost_category_user foreign key (user_id) references users (id);

alter table cost_description
    add column cost_category_id bigint;

alter table cost_description
    add constraint fk_cost_description_cost_category foreign key (cost_category_id) references cost_category (id) on delete set null;

create index idx_cost_description_cost_category on cost_description (cost_category_id);
