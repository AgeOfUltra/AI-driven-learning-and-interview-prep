CREATE TABLE topics (
                        id            UUID PRIMARY KEY,
                        slug          VARCHAR(100) NOT NULL UNIQUE,
                        title         VARCHAR(200) NOT NULL,
                        tags          VARCHAR(500) NOT NULL DEFAULT '',      -- comma separated
                        difficulty    VARCHAR(20),
                        content_md    TEXT         NOT NULL,                 -- the full original Markdown body
                        version       INT          NOT NULL DEFAULT 1,
                        section_count INT          NOT NULL DEFAULT 0,
                        created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
                        updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE sections (
                          id            UUID PRIMARY KEY,
                          topic_id      UUID         NOT NULL REFERENCES topics(id) ON DELETE CASCADE,
                          heading       VARCHAR(300) NOT NULL,
                          heading_level INT          NOT NULL,                 -- 0 = text before the first heading
                          content_md    TEXT         NOT NULL,
                          sort_order    INT          NOT NULL
);

CREATE INDEX idx_sections_topic ON sections (topic_id, sort_order);