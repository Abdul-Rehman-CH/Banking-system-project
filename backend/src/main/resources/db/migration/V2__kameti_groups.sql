-- User-created Kameti groups
ALTER TABLE kameti_circles ADD COLUMN creator_id UUID REFERENCES users(user_id);
ALTER TABLE kameti_circles ADD COLUMN current_cycle INT NOT NULL DEFAULT 1;

-- A user can create only one group (NULL creator = seeded demo circle)
ALTER TABLE kameti_circles ADD CONSTRAINT uq_kameti_circles_creator UNIQUE (creator_id);
ALTER TABLE kameti_members ADD CONSTRAINT uq_kameti_members_circle_user UNIQUE (circle_id, user_id);
