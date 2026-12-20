-- P6 only adds the OWNER membership via the businesses insert trigger, so businesses created
-- before P6 had no business_members row and their owners lost all access under the new RLS.
-- Idempotent: skips any business that already has a row for its owner.
insert into public.business_members (business_id, user_uid, role, status, invited_by_uid)
select b.id, b.owner_uid, 'OWNER', 'ACTIVE', b.owner_uid
from public.businesses b
where b.owner_uid is not null
  and not exists (
    select 1 from public.business_members m
    where m.business_id = b.id and m.user_uid = b.owner_uid
  );
