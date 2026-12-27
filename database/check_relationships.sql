-- RabiCheck physical relationships. Read only. One result per PostgreSQL FK.
-- Covers the RabiCheck schema. Conditional rules for particular rows, such as
-- a mandatory clinic for STAFF only, are explained separately in the ERD guide.
-- Each array keeps the order in the constraint, including multi-column keys.
with fks as (
  select k.oid, k.conrelid, k.confrelid, k.conkey, k.confkey,
         c.relname as child_table, n.nspname as child_schema,
         p.relname as parent_table, pn.nspname as parent_schema,
         k.convalidated as validated, k.condeferrable and k.condeferred as initially_deferred,
         array_agg(a.attname order by s.i) as child_fields,
         array_agg(b.attname order by s.i) as parent_fields,
         bool_and(a.attnotnull) as required
  from pg_constraint k
  join pg_class c on c.oid=k.conrelid
  join pg_namespace n on n.oid=c.relnamespace
  join pg_class p on p.oid=k.confrelid
  join pg_namespace pn on pn.oid=p.relnamespace
  cross join lateral generate_subscripts(k.conkey,1) s(i)
  join pg_attribute a on a.attrelid=c.oid and a.attnum=k.conkey[s.i]
  join pg_attribute b on b.attrelid=p.oid and b.attnum=k.confkey[s.i]
  where k.contype='f' and n.nspname in ('private','public')
  group by k.oid,c.relname,n.nspname,p.relname,pn.nspname
)
select parent_schema||'.'||parent_table as parent_table, parent_fields,
       case when required then '1' else '0..1' end as parents_per_child,
       child_schema||'.'||child_table as child_table, child_fields,
       case
         -- The opposite mandatory FK forces the shared ID to exist in both tables.
         when exists (
           select 1 from fks r
           where r.conrelid=f.confrelid and r.confrelid=f.conrelid
             and r.conkey=f.confkey and r.confkey=f.conkey and r.required and r.validated
         ) then '1'
         -- A non-partial, unique key in the child allows at most one match.
         when exists (
           select 1 from pg_index u
           where u.indrelid=f.conrelid and u.indisunique and u.indisvalid
             and u.indpred is null and u.indexprs is null
             and (u.indkey::smallint[])[0:u.indnkeyatts-1] <@ f.conkey
         ) then '0..1'
         else '0..*'
       end as children_per_parent, initially_deferred, validated
from fks f
order by child_table, child_fields;
