alter table node add column description varchar(255) null;
alter table node add column enabled boolean not null default true;
alter table node add column last_error varchar(1000) null;
alter table node add column last_ping_at timestamp null;
alter table node add column connector_type varchar(32) not null default 'HERMES_DASHBOARD';

alter table profile add constraint uk_profile_node_profile_key unique (node_id, profile_key);
