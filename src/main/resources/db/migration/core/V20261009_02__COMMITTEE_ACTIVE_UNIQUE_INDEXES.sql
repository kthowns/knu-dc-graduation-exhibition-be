ALTER TABLE committee_teams DROP CONSTRAINT uk_committee_teams_name;
ALTER TABLE committees DROP CONSTRAINT uk_committees_committee_team_id_name;

CREATE UNIQUE INDEX uk_committee_teams_name
    ON committee_teams (name) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX uk_committees_committee_team_id_name
    ON committees (committee_team_id, name) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX uk_committees_active_leader
    ON committees (committee_team_id) WHERE deleted_at IS NULL AND type = 'LEADER';
