create table app_setting (
  setting_key varchar(100) primary key,
  setting_value varchar(4000) not null,
  updated_at timestamp not null default current_timestamp
);
