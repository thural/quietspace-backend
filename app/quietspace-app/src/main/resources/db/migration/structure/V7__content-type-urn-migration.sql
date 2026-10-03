-- PR5: content-type URN migration (EntityType/ReactionType enums -> generic strings).
--
-- Java now persists generic content addresses (e.g. 'urn:quietspace:post') and
-- reaction kinds (e.g. 'like'/'dislike') as plain VARCHAR. Widths stay 255 so
-- Hibernate `validate` keeps matching the entity mappings (no explicit lengths).
-- Legacy rows are mapped: enum names -> URNs, photo ordinals (0=POST, 1=COMMENT,
-- 2=MESSAGE, 3=USER per EntityType declaration order) -> URNs, kinds lowercased.

ALTER TABLE notification MODIFY COLUMN content_type VARCHAR(255) DEFAULT NULL;
UPDATE notification SET content_type = CASE content_type
    WHEN 'POST' THEN 'urn:quietspace:post'
    WHEN 'COMMENT' THEN 'urn:quietspace:comment'
    WHEN 'MESSAGE' THEN 'urn:quietspace:message'
    WHEN 'USER' THEN 'urn:quietspace:user'
    ELSE content_type END
WHERE content_type IS NOT NULL;

ALTER TABLE reaction MODIFY COLUMN content_type VARCHAR(255) DEFAULT NULL;
UPDATE reaction SET content_type = CASE content_type
    WHEN 'POST' THEN 'urn:quietspace:post'
    WHEN 'COMMENT' THEN 'urn:quietspace:comment'
    WHEN 'MESSAGE' THEN 'urn:quietspace:message'
    WHEN 'USER' THEN 'urn:quietspace:user'
    ELSE content_type END
WHERE content_type IS NOT NULL;

ALTER TABLE reaction MODIFY COLUMN reaction_type VARCHAR(255) DEFAULT NULL;
UPDATE reaction SET reaction_type = LOWER(reaction_type)
WHERE reaction_type IS NOT NULL;

ALTER TABLE photo MODIFY COLUMN entity_type VARCHAR(255) DEFAULT NULL;
UPDATE photo SET entity_type = CASE entity_type
    WHEN '0' THEN 'urn:quietspace:post'
    WHEN '1' THEN 'urn:quietspace:comment'
    WHEN '2' THEN 'urn:quietspace:message'
    WHEN '3' THEN 'urn:quietspace:user'
    ELSE entity_type END
WHERE entity_type IS NOT NULL;
