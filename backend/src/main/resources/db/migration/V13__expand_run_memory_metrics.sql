alter table run add column source_platform varchar(64) null;
alter table run add column model varchar(64) null;
alter table run add column provider varchar(64) null;
alter table run add column duration_ms bigint null;
alter table run add column tool_call_count integer null;
alter table run add column child_run_count integer null;
alter table run add column estimated_cost_usd numeric(12, 4) null;
alter table run add column failure_stage varchar(128) null;
alter table run add column root_cause_category varchar(64) null;
alter table run add column has_checkpoint boolean not null default false;
alter table run add column needs_review boolean not null default false;

alter table memory_entry add column hit_count_30d integer not null default 0;
alter table memory_entry add column usefulness_score numeric(5, 2) null;
alter table memory_entry add column last_hit_at timestamp null;
alter table memory_entry add column is_pinned boolean not null default false;
alter table memory_entry add column is_stale boolean not null default false;

alter table metric_snapshot add column total_runs integer not null default 0;
alter table metric_snapshot add column succeeded_runs integer not null default 0;
alter table metric_snapshot add column failed_runs integer not null default 0;
alter table metric_snapshot add column takeover_runs integer not null default 0;
alter table metric_snapshot add column cost_per_success numeric(12, 4) null;
