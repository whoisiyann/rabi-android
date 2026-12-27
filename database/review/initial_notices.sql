-- Initial EN and FIL notices only. Run the whole block as postgres after formal approval.
-- Fill the seven NULL values in a private copy, using UTC offsets for all timestamps.
-- Never paste an unfinished template. Subsequent revisions require a separate retirement review.
do $notices$
declare
  version_label text := null;
  english_body text := null;
  filipino_body text := null;
  approver text := null;
  approval_time timestamptz := null;
  starts_at timestamptz := null;
  ends_at timestamptz := null;
begin
  if exists(select from unnest(array[version_label,english_body,filipino_body,approver]) as x(val)
            where nullif(btrim(val),'') is null or val ~* '(^[[:space:]]*(sample|draft|pending)|\[\[|\]\])')
    or btrim(english_body)=btrim(filipino_body)
    or approval_time is null or starts_at is null or ends_at is null
    or not isfinite(approval_time) or not isfinite(starts_at) or not isfinite(ends_at)
    or approval_time>statement_timestamp() or starts_at<approval_time
    or ends_at<=greatest(starts_at,statement_timestamp()) then
    raise exception 'Approved text, version, approver and valid dates are required';
  end if;
  lock table private.consent_notices in share row exclusive mode;
  if exists(select from private.consent_notices where payload_version=1) then
    raise exception 'Initial install only. Review existing notices first';
  end if;
  insert into private.consent_notices(notice_version,language_code,body,purpose,payload_version,
                                     approved_by,approved_at,effective_at,valid_through)
  select btrim(version_label),n.lang,n.body,'SHARE_WITH_CENTER',1,btrim(approver),
         approval_time,starts_at,ends_at
  from (values ('en',english_body),('fil',filipino_body)) n(lang,body);
end
$notices$;
