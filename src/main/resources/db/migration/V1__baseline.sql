create table users (
    id bigint not null auto_increment,
    email varchar(255) not null,
    password varchar(255) not null,
    username varchar(255) not null,
    primary key (id)
) engine=InnoDB;

create table employment_contract (
    end_date date,
    init_date date not null,
    id bigint not null auto_increment,
    user_id bigint not null,
    contract_type varchar(31) not null,
    primary key (id)
) engine=InnoDB;

create table employment_contract_clt (
    gross_salary decimal(15,2) not null,
    net_salary decimal(15,2) not null,
    id bigint not null,
    primary key (id)
) engine=InnoDB;

create table employment_contract_pj (
    hourly_rate decimal(15,2) not null,
    id bigint not null,
    primary key (id)
) engine=InnoDB;

create table pj_monthly_work (
    business_days integer not null,
    reference_month integer not null,
    reference_year integer not null,
    employment_contract_id bigint not null,
    id bigint not null auto_increment,
    primary key (id)
) engine=InnoDB;

create table monthly_balance (
    reference_month integer not null,
    reference_year integer not null,
    id bigint not null auto_increment,
    user_id bigint not null,
    primary key (id)
) engine=InnoDB;

create table income (
    amount decimal(15,2) not null,
    reference_date date not null,
    employment_contract_id bigint,
    id bigint not null auto_increment,
    monthly_balance_id bigint not null,
    user_id bigint not null,
    description varchar(255) not null,
    primary key (id)
) engine=InnoDB;

create table cost (
    amount decimal(15,2) not null,
    is_recurrent bit not null,
    paid bit not null,
    percentage decimal(5,2) not null,
    id bigint not null auto_increment,
    monthly_balance_id bigint not null,
    user_id bigint not null,
    description varchar(255) not null,
    calculation_type enum ('FIXED','PERCENTAGE') not null,
    primary key (id)
) engine=InnoDB;

create table credit_card_expense (
    amount decimal(10,2) not null,
    expense_date date not null,
    invoice_reference_month integer not null,
    invoice_reference_year integer not null,
    is_installment bit not null,
    id bigint not null auto_increment,
    user_id bigint not null,
    normalized_description varchar(255),
    raw_description varchar(255) not null,
    primary key (id)
) engine=InnoDB;

create table description_mapping (
    sort_position integer not null,
    id bigint not null auto_increment,
    user_id bigint not null,
    pattern varchar(500) not null,
    normalized_value varchar(255),
    type enum ('CLASSIFY','IGNORE') not null,
    primary key (id)
) engine=InnoDB;

alter table users
    add constraint UK6dotkott2kjsp8vw4d0m25fb7 unique (email);

alter table users
    add constraint UKr43af9ap4edm43mmtq01oddj6 unique (username);

alter table description_mapping
    add constraint uk_description_mapping_user_position unique (user_id, sort_position);

alter table monthly_balance
    add constraint UK8s07818r2xv4ymc9n0p4xbawp unique (reference_month, reference_year, user_id);

alter table pj_monthly_work
    add constraint UK84rydldo4gx13f2hov64c88v9 unique (employment_contract_id, reference_month, reference_year);

alter table employment_contract
    add constraint FKaqkquaa64vbwj22h5yyeuwe9i foreign key (user_id) references users (id);

alter table employment_contract_clt
    add constraint FK599t2lh9tmok2ftr7wcb6142f foreign key (id) references employment_contract (id);

alter table employment_contract_pj
    add constraint FK2d16h1iksjd1lnfuil9djn273 foreign key (id) references employment_contract (id);

alter table pj_monthly_work
    add constraint FKpd4ybgxyugkw8vguc6bhwh18r foreign key (employment_contract_id) references employment_contract (id);

alter table monthly_balance
    add constraint FKc07yqw5y8skqb8o51sxhba2hm foreign key (user_id) references users (id);

alter table income
    add constraint FK8my7asq1g3vsrsviyddbl4um2 foreign key (employment_contract_id) references employment_contract (id);

alter table income
    add constraint FK5yooqdohk9cfnuk6hlxi2ddv0 foreign key (monthly_balance_id) references monthly_balance (id);

alter table income
    add constraint FKnuw53hk0hha02go6e3itfne7t foreign key (user_id) references users (id);

alter table cost
    add constraint FKb36bnm6uroew2s6gr44cntknb foreign key (monthly_balance_id) references monthly_balance (id);

alter table cost
    add constraint FK4hy0ucroc2h7x3nlcdfqqcudj foreign key (user_id) references users (id);

alter table credit_card_expense
    add constraint FKgbt0uebadyteiprutj5ft3vv4 foreign key (user_id) references users (id);

alter table description_mapping
    add constraint FKfvyh36164oq9dkbk1rv2x4n1t foreign key (user_id) references users (id);
