-- Permit more precise self-reports without guessing a rule from an ambiguous answer.
-- Area-specific rules require an exact site set. JSON containment alone permits subsets.
-- Submitted facts use stable input codes. Clinical decisions live in sourced revisions only.
create or replace function private.check_facts(f jsonb) returns void language plpgsql set search_path='' as $$
declare t text;
begin
  if not private.named_fields(f,
      '{animal,contact,affectedAreas,skin,animalContext,reporterRelationship,timePrecision,incidentAt,incidentDate,incidentTownId,washing}',
      '{animal,contact,affectedAreas,timePrecision,washing}')
    or not private.require_text(f,'{animal,contact,timePrecision,washing}')
    or f->>'animal' not in ('DOG','CAT','OTHER','UNKNOWN')
    or f->>'contact' not in ('BITE','PUNCTURE_BITE','BLEEDING_SCRATCH','DEEP_SCRATCH','SCRATCH','MINOR_SCRATCH','NIBBLE','LICK','SALIVA','UNKNOWN')
    or f->>'skin' not in ('INTACT','BROKEN','MUCOSAL','UNKNOWN')
    or f->>'animalContext' not in ('OWN_PET','OTHER_PET','STRAY','UNKNOWN')
    or f->>'reporterRelationship' not in ('SELF','GUARDIAN','UNKNOWN')
    or f->>'washing' not in ('UNKNOWN','NOT_YET','IN_PROGRESS','UNDER_15','AT_LEAST_15')
    or jsonb_typeof(f->'affectedAreas')<>'array'
    or jsonb_array_length(f->'affectedAreas') not between 1 and 20
    or exists(select from jsonb_array_elements(f->'affectedAreas') e
       where jsonb_typeof(e)<>'string' or (e#>>'{}') not in ('HEAD_NECK','HAND_FOOT','ARM_LEG','TORSO_OTHER','RIGHT_FOREARM','LEFT_HAND','EYES','NOSE','MOUTH','OTHER_MUCOSA','UNKNOWN'))
    or (f ? 'incidentTownId' and not exists(select from public.towns where id=f->>'incidentTownId')) then
    raise sqlstate 'PT422' using message='INVALID_FACTS';
  end if;
  t:=f->>'timePrecision';
  if t not in ('UNKNOWN','DATE','APPROXIMATE','EXACT')
    or (f ? 'incidentAt')<>(t in ('APPROXIMATE','EXACT'))
    or (f ? 'incidentDate')<>(t='DATE')
    or (f ? 'incidentAt' and (f->>'incidentAt' !~ '(Z|[+-][0-9]{2}:[0-9]{2})$'
      or (f->>'incidentAt')::timestamptz>clock_timestamp()+interval '2 minutes'))
    or (f ? 'incidentDate' and (f->>'incidentDate' !~ '^[0-9]{4}-[0-9]{2}-[0-9]{2}$'
      or (f->>'incidentDate')::date>(now() at time zone 'Asia/Manila')::date)) then
    raise sqlstate 'PT422' using message='INVALID_INCIDENT_TIME';
  end if;
end $$;

create or replace function private.check_education(f jsonb, result jsonb, lang text)
returns void language plpgsql set search_path='' as $$
declare matched integer; category text;
begin
  if result is null then return; end if;
  if f->>'animal' not in ('DOG','CAT') or
     (f->>'contact' in ('MINOR_SCRATCH','NIBBLE') and
       (f->>'skin' in ('MUCOSAL','BROKEN') or jsonb_array_length(f->'affectedAreas')<>1)) or
     (f->>'contact' in ('BLEEDING_SCRATCH','PUNCTURE_BITE') and f->>'skin' in ('INTACT','MUCOSAL')) then
    raise sqlstate 'PT422' using message='INVALID_EDUCATIONAL_RESULT';
  end if;
  if not private.named_fields(result,'{category,ruleVersionId}','{category,ruleVersionId}')
     or result->>'category' not in ('I','II','III') then
    raise sqlstate 'PT422' using message='INVALID_EDUCATIONAL_RESULT';
  end if;
  select count(*), min(rule->>'category') into matched,category
  from private.releases v cross join lateral jsonb_array_elements(v.body->'rules') rule
  where v.kind='RULE_SET' and v."versionId"=(result->>'ruleVersionId')::uuid and v.locale=lang and (v."validThrough" is null or v."validThrough">clock_timestamp())
    and jsonb_typeof(rule->'match')='object' and rule->'match'<>'{}'::jsonb and f @> (rule->'match')
    and (not ((rule->'match') ? 'affectedAreas') or f->'affectedAreas'=rule->'match'->'affectedAreas');
  if matched<>1 or category is distinct from (result->>'category') then
    raise sqlstate 'PT422' using message='INVALID_EDUCATIONAL_RESULT';
  end if;
end $$;
