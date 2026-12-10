BEGIN;
SELECT pg_advisory_xact_lock(20260707, 27453);

DO $$
DECLARE
    source_url constant text := 'https://tuyensinh.utc.edu.vn/?q=node/27453';
    source_title constant text := 'Quy tắc quy đổi điểm trúng tuyển đại học chính quy UTC năm 2026';
    published_time constant timestamptz := '2026-07-07 18:19:00+07';
    -- Pairs are [original score, equivalent 2026 THPT score], ordered by original score.
    conversion_tables constant jsonb := '{
        "HOC_BA": [[21,16],[23.67,18.75],[26.07,21.75],[27.63,24.75],[28.63,26],[29.37,27.50],[29.80,28.20],[30,30]],
        "TSA": [[39.63,16],[41.77,17.25],[44.16,18.75],[48.47,21.10],[53.68,23.50],[58.72,25.10],[64.40,26.75],[71.85,28.25],[82.76,29.50],[100,30]],
        "HSA": [[56.74,16],[62,17.77],[75,21.73],[86,23.77],[104,26.52],[119,28.98],[127,29.75],[150,30]],
        "DGNL_HCM": [[526,16],[643,18.75],[745,21.75],[877,24.75],[946,26],[1004,27.50],[1139,28.20],[1200,30]]
    }';
    target record;
    anchor_list jsonb;
    document_key bigint;
    revision_key bigint;
    rule_key bigint;
    version_key bigint;
    input_key bigint;
BEGIN
    INSERT INTO campuses(code,name)
    VALUES ('GSA','Trường Đại học Giao thông vận tải - Phân hiệu TP.HCM')
    ON CONFLICT (code) DO NOTHING;

    INSERT INTO knowledge_documents(canonical_url) VALUES (source_url)
    ON CONFLICT (canonical_url) DO NOTHING;
    SELECT id INTO STRICT document_key FROM knowledge_documents WHERE canonical_url=source_url;

    -- The verified revision is reference metadata for the calculator, without a RAG index.
    INSERT INTO document_revisions(document_id,admission_year,title,official_url,
        content_hash,pipeline_key,embedding_model,status,source_verified,updated_at)
    VALUES (document_key,2026,source_title,source_url,md5(conversion_tables::text),
        'utc-score-conversion-2026','NONE','ARCHIVED',true,published_time)
    ON CONFLICT DO NOTHING;
    SELECT id INTO STRICT revision_key FROM document_revisions
    WHERE document_id=document_key AND pipeline_key='utc-score-conversion-2026'
      AND content_hash=md5(conversion_tables::text) AND embedding_model='NONE';

    FOR target IN
        SELECT c.id AS campus_id, m.id AS method_id, t.input_code, t.input_label
        FROM (VALUES
            ('GHA','PT2','HOC_BA','Điểm học bạ THPT cần quy đổi (thang 30)'),
            ('GSA','PT2','HOC_BA','Điểm học bạ THPT cần quy đổi (thang 30)'),
            ('GHA','PT3','HSA','Điểm HSA ĐHQG Hà Nội (thang 150)'),
            ('GSA','PT3','DGNL_HCM','Điểm ĐGNL ĐHQG TP.HCM (thang 1.200)'),
            ('GHA','PT4','TSA','Điểm TSA Đại học Bách khoa Hà Nội (thang 100)')
        ) t(campus_code,method_code,input_code,input_label)
        JOIN campuses c ON c.code=t.campus_code
        JOIN admission_methods m ON m.code=t.method_code
        ORDER BY c.id,m.id
    LOOP
        INSERT INTO score_rules(campus_id,admission_year,method_id)
        VALUES (target.campus_id,2026,target.method_id) ON CONFLICT DO NOTHING;
        SELECT id INTO STRICT rule_key FROM score_rules
        WHERE campus_id=target.campus_id AND admission_year=2026 AND method_id=target.method_id
        FOR UPDATE;

        IF EXISTS (SELECT 1 FROM score_rule_versions
            WHERE score_rule_id=rule_key AND source_revision_id=revision_key
              AND formula_key='LINEAR_INTERPOLATION') THEN
            CONTINUE;
        END IF;

        -- Supersede only the original seed. Preserve any separately published rule.
        IF EXISTS (
            SELECT 1 FROM score_rule_versions v
            JOIN document_revisions d ON d.id=v.source_revision_id
            WHERE v.score_rule_id=rule_key AND v.status='PUBLISHED'
              AND (v.version_no<>1 OR d.pipeline_key<>'utc-module-seed-2026')
        ) THEN
            CONTINUE;
        END IF;
        UPDATE score_rule_versions
        SET status='ARCHIVED', lock_version=lock_version+1, updated_at=now()
        WHERE score_rule_id=rule_key AND status='PUBLISHED';

        INSERT INTO score_rule_versions(score_rule_id,version_no,status,source_revision_id,
            formula_key,formula_config,output_scale_code,published_at,updated_at)
        SELECT rule_key,coalesce(max(version_no),0)+1,'PUBLISHED',revision_key,
            'LINEAR_INTERPOLATION','{"decimal_places":2}'::jsonb,'30',published_time,now()
        FROM score_rule_versions WHERE score_rule_id=rule_key
        RETURNING id INTO version_key;

        anchor_list := conversion_tables -> target.input_code;
        INSERT INTO score_rule_inputs(rule_version_id,input_kind,input_code,label,is_required,min_value,max_value)
        VALUES (version_key,'EXAM',target.input_code,target.input_label,true,
            (anchor_list -> 0 ->> 0)::numeric,(anchor_list -> -1 ->> 0)::numeric)
        RETURNING id INTO input_key;

        -- For interpolation, lower_bound is the input coordinate, not a band boundary.
        INSERT INTO score_rule_bands(rule_input_id,lower_bound,converted_value)
        SELECT input_key,(anchor ->> 0)::numeric,(anchor ->> 1)::numeric
        FROM jsonb_array_elements(anchor_list) anchor;

        UPDATE score_rules SET publication_version=publication_version+1 WHERE id=rule_key;
    END LOOP;
END $$;

COMMIT;
