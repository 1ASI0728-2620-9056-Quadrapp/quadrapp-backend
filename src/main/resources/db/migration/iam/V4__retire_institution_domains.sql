-- An institution admin can retire one of its domains (US30, scenario 2). The row is kept so the
-- accounts already verified on the domain keep signing in; a retired domain enables no new account,
-- and it no longer blocks claiming the domain again, by the same institution or another one.
ALTER TABLE iam.institution_domains ADD COLUMN retired_at timestamptz;

DROP INDEX iam.uk_institution_domains_verified_domain;
CREATE UNIQUE INDEX uk_institution_domains_verified_domain
    ON iam.institution_domains (domain) WHERE verified_at IS NOT NULL AND retired_at IS NULL;

ALTER TABLE iam.institution_domains DROP CONSTRAINT uk_institution_domains_institution_domain;
CREATE UNIQUE INDEX uk_institution_domains_institution_domain
    ON iam.institution_domains (institution_id, domain) WHERE retired_at IS NULL;
