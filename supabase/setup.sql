-- ============================================================================
-- Civil QA/QC Field Density Test (FDT) & Document Control Management System
-- Complete Supabase PostgreSQL Setup Script
-- Includes:
--   1. Extensions & Utility Trigger Functions
--   2. 14 Core Relational Tables with UUID PKs, Timestamps & Foreign Keys:
--        - profiles
--        - projects
--        - project_members
--        - packages
--        - roads_structures
--        - layer_types
--        - acceptance_criteria
--        - fdt_records
--        - fdt_test_spots
--        - fdt_retest_links
--        - fdt_corrective_actions
--        - fdt_attachments
--        - fdt_audit_logs
--        - import_batches
--   3. Performance Indexes
--   4. Non-Recursive Security Definer RBAC Helpers
--   5. Row Level Security (RLS) Policies for Multi-User Project Isolation
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ----------------------------------------------------------------------------
-- 1. UTILITY TRIGGERS & HELPER FUNCTIONS
-- ----------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION public.set_updated_at()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    NEW.updated_at := timezone('utc', now());
    RETURN NEW;
END;
$$;

-- ============================================================================
-- 2. TABLES
-- ============================================================================

-- 2.1 profiles (1:1 with auth.users)
CREATE TABLE IF NOT EXISTS public.profiles (
    id              UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    display_name    TEXT NOT NULL CHECK (char_length(trim(display_name)) BETWEEN 1 AND 120),
    email           TEXT NOT NULL UNIQUE CHECK (char_length(trim(email)) BETWEEN 3 AND 254),
    photo_url       TEXT,
    role_title      TEXT NOT NULL DEFAULT 'QA_QC_Engineer' CHECK (
        role_title IN (
            'Administrator',
            'QA_QC_Manager',
            'QA_QC_Engineer',
            'Site_Engineer',
            'Laboratory_Coordinator',
            'Document_Controller',
            'Viewer'
        )
    ),
    employee_code   TEXT,
    phone           TEXT,
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now())
);

-- 2.2 projects
CREATE TABLE IF NOT EXISTS public.projects (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_uid                   UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    project_name                TEXT NOT NULL CHECK (char_length(trim(project_name)) BETWEEN 2 AND 200),
    contract_number             TEXT NOT NULL CHECK (char_length(trim(contract_number)) BETWEEN 1 AND 100),
    employer                    TEXT,
    consultant                  TEXT,
    contractor                  TEXT,
    location                    TEXT,
    start_date                  DATE,
    completion_date             DATE,
    description                 TEXT,
    active                      BOOLEAN NOT NULL DEFAULT TRUE,
    employer_logo_url           TEXT,
    consultant_logo_url         TEXT,
    contractor_logo_url         TEXT,
    ref_prefix                  TEXT NOT NULL DEFAULT 'FDT-',
    next_ref_sequence           INTEGER NOT NULL DEFAULT 1 CHECK (next_ref_sequence >= 1),
    default_acceptance_pct      NUMERIC(5, 2) NOT NULL DEFAULT 95.00 CHECK (default_acceptance_pct BETWEEN 50.00 AND 120.00),
    archived                    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at                  TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at                  TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT uq_projects_owner_contract UNIQUE (owner_uid, contract_number)
);

-- 2.3 project_members
CREATE TABLE IF NOT EXISTS public.project_members (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id      UUID NOT NULL REFERENCES public.projects(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    role            TEXT NOT NULL DEFAULT 'Viewer' CHECK (
        role IN (
            'Administrator',
            'QA_QC_Manager',
            'QA_QC_Engineer',
            'Site_Engineer',
            'Laboratory_Coordinator',
            'Document_Controller',
            'Viewer'
        )
    ),
    invited_by      UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    joined_at       TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT uq_project_member UNIQUE (project_id, user_id)
);

-- 2.4 packages (Packages / Zones / Contract Sections)
CREATE TABLE IF NOT EXISTS public.packages (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id      UUID NOT NULL REFERENCES public.projects(id) ON DELETE CASCADE,
    package_code    TEXT NOT NULL CHECK (char_length(trim(package_code)) BETWEEN 1 AND 60),
    package_name    TEXT NOT NULL CHECK (char_length(trim(package_name)) BETWEEN 1 AND 160),
    description     TEXT,
    sort_order      INTEGER NOT NULL DEFAULT 0,
    archived        BOOLEAN NOT NULL DEFAULT FALSE,
    created_by      UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT uq_package_per_project UNIQUE (project_id, package_code)
);

-- 2.5 roads_structures (Roads / Structures / Utility Corridors)
CREATE TABLE IF NOT EXISTS public.roads_structures (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id          UUID NOT NULL REFERENCES public.projects(id) ON DELETE CASCADE,
    package_id          UUID REFERENCES public.packages(id) ON DELETE SET NULL,
    name                TEXT NOT NULL CHECK (char_length(trim(name)) BETWEEN 1 AND 180),
    structure_category  TEXT NOT NULL DEFAULT 'ROAD' CHECK (
        structure_category IN ('ROAD', 'BRIDGE', 'CULVERT', 'RETAINING_WALL', 'UTILITY_TRENCH', 'EMBANKMENT', 'OTHER')
    ),
    chainage_start      TEXT,
    chainage_end        TEXT,
    notes               TEXT,
    sort_order          INTEGER NOT NULL DEFAULT 0,
    archived            BOOLEAN NOT NULL DEFAULT FALSE,
    created_by          UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT uq_road_structure_per_project UNIQUE (project_id, name)
);

-- 2.6 layer_types (Compaction Layers & Material Classifications)
CREATE TABLE IF NOT EXISTS public.layer_types (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id          UUID NOT NULL REFERENCES public.projects(id) ON DELETE CASCADE,
    layer_name          TEXT NOT NULL CHECK (char_length(trim(layer_name)) BETWEEN 1 AND 120),
    default_soil_type   TEXT,
    typical_thickness_mm NUMERIC(7, 2) CHECK (typical_thickness_mm IS NULL OR typical_thickness_mm > 0),
    fdt_required        BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order          INTEGER NOT NULL DEFAULT 0,
    archived            BOOLEAN NOT NULL DEFAULT FALSE,
    created_by          UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT uq_layer_type_per_project UNIQUE (project_id, layer_name)
);

-- 2.7 acceptance_criteria (Project & Layer Compaction Specifications)
CREATE TABLE IF NOT EXISTS public.acceptance_criteria (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id              UUID NOT NULL REFERENCES public.projects(id) ON DELETE CASCADE,
    layer_type_id           UUID REFERENCES public.layer_types(id) ON DELETE CASCADE,
    layer_name              TEXT NOT NULL CHECK (char_length(trim(layer_name)) BETWEEN 1 AND 120),
    min_compaction_pct      NUMERIC(5, 2) NOT NULL CHECK (min_compaction_pct BETWEEN 50.00 AND 120.00),
    moisture_tolerance_pct  NUMERIC(4, 2) CHECK (moisture_tolerance_pct IS NULL OR moisture_tolerance_pct >= 0),
    max_lift_thickness_mm   NUMERIC(7, 2) CHECK (max_lift_thickness_mm IS NULL OR max_lift_thickness_mm > 0),
    testing_standard        TEXT NOT NULL DEFAULT 'ASTM' CHECK (testing_standard IN ('ASTM', 'BSEN')),
    spec_clause_reference   TEXT,
    notes                   TEXT,
    effective_from          DATE,
    created_by              UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT uq_acceptance_criteria_layer UNIQUE (project_id, layer_name, testing_standard)
);

-- 2.8 import_batches (Created before fdt_records so fdt_records can reference import_batch_id)
CREATE TABLE IF NOT EXISTS public.import_batches (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id          UUID NOT NULL REFERENCES public.projects(id) ON DELETE CASCADE,
    file_name           TEXT NOT NULL CHECK (char_length(trim(file_name)) BETWEEN 1 AND 240),
    file_type           TEXT NOT NULL CHECK (file_type IN ('CSV', 'XLSX', 'XLS', 'PDF', 'JSON')),
    import_kind         TEXT NOT NULL DEFAULT 'FDT_REGISTER' CHECK (
        import_kind IN ('FDT_REGISTER', 'WIR_LOG', 'LAB_RESULTS', 'MATERIAL_TESTING')
    ),
    total_rows_parsed   INTEGER NOT NULL DEFAULT 0 CHECK (total_rows_parsed >= 0),
    imported_count      INTEGER NOT NULL DEFAULT 0 CHECK (imported_count >= 0),
    skipped_blank_count INTEGER NOT NULL DEFAULT 0 CHECK (skipped_blank_count >= 0),
    flagged_count       INTEGER NOT NULL DEFAULT 0 CHECK (flagged_count >= 0),
    duplicate_count     INTEGER NOT NULL DEFAULT 0 CHECK (duplicate_count >= 0),
    error_summary       TEXT,
    imported_by         UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    imported_by_name    TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now())
);

-- 2.9 fdt_records (Main FDT Register + Inline Document Control + Soft/Original Tracking)
CREATE TABLE IF NOT EXISTS public.fdt_records (
    id                              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id                      UUID NOT NULL REFERENCES public.projects(id) ON DELETE CASCADE,
    package_id                      UUID REFERENCES public.packages(id) ON DELETE SET NULL,
    road_structure_id               UUID REFERENCES public.roads_structures(id) ON DELETE SET NULL,
    layer_type_id                   UUID REFERENCES public.layer_types(id) ON DELETE SET NULL,
    acceptance_criteria_id          UUID REFERENCES public.acceptance_criteria(id) ON DELETE SET NULL,
    import_batch_id                 UUID REFERENCES public.import_batches(id) ON DELETE SET NULL,

    serial_number                   INTEGER NOT NULL CHECK (serial_number >= 0),
    testing_date                    DATE NOT NULL,
    test_request_number             TEXT,
    wir_number                      TEXT,
    sender_ref_number               TEXT NOT NULL CHECK (char_length(trim(sender_ref_number)) BETWEEN 1 AND 100),
    fdt_report_number               TEXT,
    laboratory_name                 TEXT,

    package_name                    TEXT,
    road_structure                  TEXT,
    chainage_from                   TEXT,
    chainage_to                     TEXT,
    location_display                TEXT,
    side                            TEXT,
    layer_ref_no                    TEXT,
    layer_reference                 TEXT,
    soil_type                       TEXT,
    layer_thickness_mm              NUMERIC(7, 2) CHECK (layer_thickness_mm IS NULL OR layer_thickness_mm >= 0),

    test_method                     TEXT NOT NULL DEFAULT 'ASTM' CHECK (test_method IN ('ASTM', 'BSEN')),
    mdd                             NUMERIC(6, 4) CHECK (mdd IS NULL OR (mdd > 0 AND mdd <= 10)),
    omc                             NUMERIC(5, 2) CHECK (omc IS NULL OR (omc >= 0 AND omc <= 100)),
    acceptance_threshold            NUMERIC(5, 2) NOT NULL DEFAULT 95.00 CHECK (acceptance_threshold BETWEEN 50.00 AND 120.00),
    has_configured_criteria         BOOLEAN NOT NULL DEFAULT TRUE,

    required_tests                  INTEGER NOT NULL DEFAULT 1 CHECK (required_tests >= 0),
    total_tests_done                INTEGER NOT NULL DEFAULT 0 CHECK (total_tests_done >= 0),
    overall_result                  TEXT NOT NULL DEFAULT 'PENDING' CHECK (
        overall_result IN ('PASS', 'FAIL', 'PENDING', 'CANCELLED', 'MANUAL')
    ),
    test_category                   TEXT NOT NULL DEFAULT 'REGULAR' CHECK (
        test_category IN ('REGULAR', 'RETEST', 'DEEP_TEST')
    ),
    status                          TEXT NOT NULL DEFAULT 'SAVED' CHECK (
        status IN ('DRAFT', 'SAVED', 'SUBMITTED', 'REVIEWED', 'CANCELLED')
    ),
    retest_count                    INTEGER NOT NULL DEFAULT 0 CHECK (retest_count >= 0),
    remarks                         TEXT,

    -- Laboratory & Consultant Approval
    lab_report_number               TEXT,
    lab_report_status               TEXT NOT NULL DEFAULT 'PENDING' CHECK (
        lab_report_status IN ('PENDING', 'RECEIVED', 'UNDER_REVIEW', 'APPROVED', 'REJECTED')
    ),
    lab_report_date                 DATE,
    lab_field_density               NUMERIC(6, 4) CHECK (lab_field_density IS NULL OR (lab_field_density > 0 AND lab_field_density <= 10)),
    lab_compaction_pct              NUMERIC(6, 2) CHECK (lab_compaction_pct IS NULL OR (lab_compaction_pct >= 0 AND lab_compaction_pct <= 200)),
    lab_report_notes                TEXT,
    consultant_approval_status      TEXT NOT NULL DEFAULT 'PENDING' CHECK (
        consultant_approval_status IN ('PENDING', 'APPROVED', 'REJECTED', 'REVISE_RESUBMIT')
    ),
    consultant_approved_by          TEXT,
    consultant_approved_date        DATE,
    consultant_approval_remarks     TEXT,

    -- Soft Copy & Original Physical Report Document Control
    soft_copy_received              BOOLEAN NOT NULL DEFAULT FALSE,
    soft_copy_received_date         DATE,
    soft_copy_file_name             TEXT,
    original_hard_copy_status       TEXT NOT NULL DEFAULT 'NO' CHECK (
        original_hard_copy_status IN ('NO', 'PENDING', 'YES')
    ),
    original_received_date          DATE,
    original_received_timestamp     TIMESTAMPTZ,
    original_received_by            TEXT,
    original_received_by_uid        UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    original_scan_file_name         TEXT,
    original_verification_status    TEXT NOT NULL DEFAULT 'NOT_APPLICABLE' CHECK (
        original_verification_status IN ('NOT_APPLICABLE', 'AWAITING_VERIFICATION', 'VERIFIED', 'REJECTED')
    ),
    original_verified_by            TEXT,
    original_verified_date          DATE,
    doc_control_status              TEXT NOT NULL DEFAULT 'MISSING_SOFT_COPY' CHECK (
        doc_control_status IN (
            'MISSING_SOFT_COPY',
            'SOFT_COPY_RECEIVED_ORIGINAL_PENDING',
            'ORIGINAL_RECEIVED_SCANNED_RECORDED',
            'VERIFIED_ARCHIVED'
        )
    ),
    doc_controller_remarks          TEXT,

    archived                        BOOLEAN NOT NULL DEFAULT FALSE,
    created_by                      UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    modified_by                     UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    created_at                      TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at                      TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),

    CONSTRAINT uq_fdt_sender_ref_per_project UNIQUE (project_id, sender_ref_number),
    -- Enforce physical receipt invariant: ORIGINAL_HARD_COPY_STATUS = 'YES' requires receiver + scan
    CONSTRAINT chk_original_physical_receipt_proof CHECK (
        original_hard_copy_status <> 'YES'
        OR (
            original_received_by IS NOT NULL
            AND char_length(trim(original_received_by)) > 0
            AND original_scan_file_name IS NOT NULL
            AND char_length(trim(original_scan_file_name)) > 0
        )
    )
);

-- 2.10 fdt_test_spots (Individual Test Points within an FDT Record)
CREATE TABLE IF NOT EXISTS public.fdt_test_spots (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id              UUID NOT NULL REFERENCES public.projects(id) ON DELETE CASCADE,
    fdt_record_id           UUID NOT NULL REFERENCES public.fdt_records(id) ON DELETE CASCADE,
    test_no                 INTEGER NOT NULL DEFAULT 1 CHECK (test_no >= 1),
    spot_chainage           TEXT NOT NULL CHECK (char_length(trim(spot_chainage)) BETWEEN 1 AND 80),
    spot_position           TEXT,
    offset_distance         TEXT,
    depth_mm                NUMERIC(7, 2) CHECK (depth_mm IS NULL OR depth_mm >= 0),
    zone                    TEXT,
    sheet_no                TEXT,
    trench_no               TEXT,
    wet_density             NUMERIC(6, 4) CHECK (wet_density IS NULL OR (wet_density > 0 AND wet_density <= 10)),
    sand_weight_grams       NUMERIC(9, 2) CHECK (sand_weight_grams IS NULL OR sand_weight_grams >= 0),
    moisture_content_pct    NUMERIC(5, 2) CHECK (moisture_content_pct IS NULL OR (moisture_content_pct >= 0 AND moisture_content_pct <= 100)),
    field_dry_density       NUMERIC(6, 4) CHECK (field_dry_density IS NULL OR (field_dry_density > 0 AND field_dry_density <= 10)),
    mdd_override            NUMERIC(6, 4) CHECK (mdd_override IS NULL OR (mdd_override > 0 AND mdd_override <= 10)),
    omc_override            NUMERIC(5, 2) CHECK (omc_override IS NULL OR (omc_override >= 0 AND omc_override <= 100)),
    compaction_pct          NUMERIC(6, 2) CHECK (compaction_pct IS NULL OR (compaction_pct >= 0 AND compaction_pct <= 200)),
    result                  TEXT NOT NULL DEFAULT 'PENDING' CHECK (
        result IN ('PASS', 'FAIL', 'PENDING', 'CANCELLED', 'MANUAL')
    ),
    manual_assessed         BOOLEAN NOT NULL DEFAULT FALSE,
    remarks                 TEXT,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now())
);

-- 2.11 fdt_retest_links (Parent Failed FDT -> Retest / Deep Test Relationship)
CREATE TABLE IF NOT EXISTS public.fdt_retest_links (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id          UUID NOT NULL REFERENCES public.projects(id) ON DELETE CASCADE,
    parent_fdt_id       UUID NOT NULL REFERENCES public.fdt_records(id) ON DELETE CASCADE,
    retest_fdt_id       UUID NOT NULL REFERENCES public.fdt_records(id) ON DELETE CASCADE,
    link_type           TEXT NOT NULL DEFAULT 'RETEST' CHECK (link_type IN ('RETEST', 'DEEP_TEST', 'FOLLOW_UP')),
    retest_sequence     INTEGER NOT NULL DEFAULT 1 CHECK (retest_sequence >= 1),
    reason              TEXT,
    linked_by           UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT chk_no_self_retest CHECK (parent_fdt_id <> retest_fdt_id),
    CONSTRAINT uq_retest_link_pair UNIQUE (parent_fdt_id, retest_fdt_id)
);

-- 2.12 fdt_corrective_actions (NCR / Remediation Tracking for Failed Tests)
CREATE TABLE IF NOT EXISTS public.fdt_corrective_actions (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id          UUID NOT NULL REFERENCES public.projects(id) ON DELETE CASCADE,
    fdt_record_id       UUID NOT NULL REFERENCES public.fdt_records(id) ON DELETE CASCADE,
    fdt_spot_id         UUID REFERENCES public.fdt_test_spots(id) ON DELETE SET NULL,
    action_title        TEXT NOT NULL CHECK (char_length(trim(action_title)) BETWEEN 1 AND 180),
    action_description  TEXT NOT NULL CHECK (char_length(trim(action_description)) >= 1),
    root_cause          TEXT,
    assigned_to         UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    due_date            DATE,
    status              TEXT NOT NULL DEFAULT 'OPEN' CHECK (
        status IN ('OPEN', 'IN_PROGRESS', 'COMPLETED', 'VERIFIED', 'CANCELLED')
    ),
    completed_at        TIMESTAMPTZ,
    verified_by         UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    verified_at         TIMESTAMPTZ,
    verification_notes  TEXT,
    created_by          UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now())
);

-- 2.13 fdt_attachments (Site Photos, Sketches, Soft-Copy PDFs & Original Signed Scans)
CREATE TABLE IF NOT EXISTS public.fdt_attachments (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id          UUID NOT NULL REFERENCES public.projects(id) ON DELETE CASCADE,
    fdt_record_id       UUID NOT NULL REFERENCES public.fdt_records(id) ON DELETE CASCADE,
    fdt_spot_id         UUID REFERENCES public.fdt_test_spots(id) ON DELETE SET NULL,
    attachment_kind     TEXT NOT NULL CHECK (
        attachment_kind IN (
            'SITE_PHOTO',
            'HANDWRITTEN_NOTE',
            'TECHNICAL_SKETCH',
            'LAB_REPORT_PDF',
            'SOFT_COPY_PDF',
            'ORIGINAL_HARD_COPY_SCAN'
        )
    ),
    file_name           TEXT NOT NULL CHECK (char_length(trim(file_name)) BETWEEN 1 AND 240),
    mime_type           TEXT NOT NULL DEFAULT 'application/octet-stream',
    file_size_bytes     BIGINT CHECK (file_size_bytes IS NULL OR file_size_bytes >= 0),
    storage_bucket      TEXT NOT NULL DEFAULT 'fdt-documents',
    storage_path        TEXT NOT NULL CHECK (char_length(trim(storage_path)) >= 1),
    caption             TEXT,
    checksum_sha256     TEXT,
    is_protected        BOOLEAN NOT NULL DEFAULT FALSE,
    uploaded_by         UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    uploaded_by_name    TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now())
);

-- 2.14 fdt_audit_logs (Immutable Audit Trail for Every Upload, Approval, Edit & Physical Receipt)
CREATE TABLE IF NOT EXISTS public.fdt_audit_logs (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id          UUID NOT NULL REFERENCES public.projects(id) ON DELETE CASCADE,
    fdt_record_id       UUID REFERENCES public.fdt_records(id) ON DELETE SET NULL,
    entity_type         TEXT NOT NULL CHECK (char_length(trim(entity_type)) BETWEEN 1 AND 60),
    entity_id           UUID NOT NULL,
    entity_ref          TEXT,
    action              TEXT NOT NULL CHECK (char_length(trim(action)) BETWEEN 1 AND 60),
    actor_uid           UUID NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
    actor_name          TEXT,
    actor_role          TEXT,
    previous_summary    TEXT,
    new_summary         TEXT,
    notes               TEXT,
    metadata            JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now())
);

-- ============================================================================
-- 3. UPDATED_AT TRIGGERS & PROJECT OWNER AUTO-MEMBERSHIP
-- ============================================================================

CREATE TRIGGER trg_profiles_updated_at BEFORE UPDATE ON public.profiles FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();
CREATE TRIGGER trg_projects_updated_at BEFORE UPDATE ON public.projects FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();
CREATE TRIGGER trg_project_members_updated_at BEFORE UPDATE ON public.project_members FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();
CREATE TRIGGER trg_packages_updated_at BEFORE UPDATE ON public.packages FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();
CREATE TRIGGER trg_roads_structures_updated_at BEFORE UPDATE ON public.roads_structures FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();
CREATE TRIGGER trg_layer_types_updated_at BEFORE UPDATE ON public.layer_types FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();
CREATE TRIGGER trg_acceptance_criteria_updated_at BEFORE UPDATE ON public.acceptance_criteria FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();
CREATE TRIGGER trg_import_batches_updated_at BEFORE UPDATE ON public.import_batches FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();
CREATE TRIGGER trg_fdt_records_updated_at BEFORE UPDATE ON public.fdt_records FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();
CREATE TRIGGER trg_fdt_test_spots_updated_at BEFORE UPDATE ON public.fdt_test_spots FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();
CREATE TRIGGER trg_fdt_retest_links_updated_at BEFORE UPDATE ON public.fdt_retest_links FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();
CREATE TRIGGER trg_fdt_corrective_actions_updated_at BEFORE UPDATE ON public.fdt_corrective_actions FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();
CREATE TRIGGER trg_fdt_attachments_updated_at BEFORE UPDATE ON public.fdt_attachments FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();
CREATE TRIGGER trg_fdt_audit_logs_updated_at BEFORE UPDATE ON public.fdt_audit_logs FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

-- Automatically enroll the project creator as Administrator in project_members
CREATE OR REPLACE FUNCTION public.enroll_project_owner_as_admin()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    INSERT INTO public.project_members (project_id, user_id, role, invited_by, is_active)
    VALUES (NEW.id, NEW.owner_uid, 'Administrator', NEW.owner_uid, TRUE)
    ON CONFLICT (project_id, user_id) DO UPDATE
        SET role = 'Administrator', is_active = TRUE;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_projects_enroll_owner
    AFTER INSERT ON public.projects
    FOR EACH ROW
    EXECUTE FUNCTION public.enroll_project_owner_as_admin();

-- ============================================================================
-- 4. INDEXES
-- ============================================================================

-- profiles
CREATE INDEX IF NOT EXISTS idx_profiles_email ON public.profiles (email);
CREATE INDEX IF NOT EXISTS idx_profiles_role_title ON public.profiles (role_title);

-- projects
CREATE INDEX IF NOT EXISTS idx_projects_owner_uid ON public.projects (owner_uid);
CREATE INDEX IF NOT EXISTS idx_projects_active_archived ON public.projects (active, archived);

-- project_members
CREATE INDEX IF NOT EXISTS idx_project_members_user_id ON public.project_members (user_id);
CREATE INDEX IF NOT EXISTS idx_project_members_project_role ON public.project_members (project_id, role) WHERE is_active = TRUE;

-- packages / roads_structures / layer_types / acceptance_criteria
CREATE INDEX IF NOT EXISTS idx_packages_project_id ON public.packages (project_id);
CREATE INDEX IF NOT EXISTS idx_roads_structures_project_id ON public.roads_structures (project_id);
CREATE INDEX IF NOT EXISTS idx_roads_structures_package_id ON public.roads_structures (package_id);
CREATE INDEX IF NOT EXISTS idx_layer_types_project_id ON public.layer_types (project_id);
CREATE INDEX IF NOT EXISTS idx_acceptance_criteria_project_id ON public.acceptance_criteria (project_id);
CREATE INDEX IF NOT EXISTS idx_acceptance_criteria_layer_type_id ON public.acceptance_criteria (layer_type_id);

-- import_batches
CREATE INDEX IF NOT EXISTS idx_import_batches_project_created ON public.import_batches (project_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_import_batches_imported_by ON public.import_batches (imported_by);

-- fdt_records
CREATE INDEX IF NOT EXISTS idx_fdt_records_project_date ON public.fdt_records (project_id, testing_date DESC) WHERE archived = FALSE;
CREATE INDEX IF NOT EXISTS idx_fdt_records_project_result ON public.fdt_records (project_id, overall_result) WHERE archived = FALSE;
CREATE INDEX IF NOT EXISTS idx_fdt_records_project_doc_status ON public.fdt_records (project_id, doc_control_status) WHERE archived = FALSE;
CREATE INDEX IF NOT EXISTS idx_fdt_records_project_soft_orig ON public.fdt_records (project_id, soft_copy_received, original_hard_copy_status, original_verification_status);
CREATE INDEX IF NOT EXISTS idx_fdt_records_wir_number ON public.fdt_records (project_id, wir_number);
CREATE INDEX IF NOT EXISTS idx_fdt_records_lab_report_number ON public.fdt_records (project_id, lab_report_number);
CREATE INDEX IF NOT EXISTS idx_fdt_records_fdt_report_number ON public.fdt_records (project_id, fdt_report_number);
CREATE INDEX IF NOT EXISTS idx_fdt_records_created_by ON public.fdt_records (created_by);
CREATE INDEX IF NOT EXISTS idx_fdt_records_import_batch ON public.fdt_records (import_batch_id);

-- fdt_test_spots
CREATE INDEX IF NOT EXISTS idx_fdt_test_spots_record_id ON public.fdt_test_spots (fdt_record_id, test_no);
CREATE INDEX IF NOT EXISTS idx_fdt_test_spots_project_result ON public.fdt_test_spots (project_id, result);
CREATE INDEX IF NOT EXISTS idx_fdt_test_spots_chainage ON public.fdt_test_spots (project_id, spot_chainage);

-- fdt_retest_links
CREATE INDEX IF NOT EXISTS idx_fdt_retest_links_parent ON public.fdt_retest_links (parent_fdt_id);
CREATE INDEX IF NOT EXISTS idx_fdt_retest_links_retest ON public.fdt_retest_links (retest_fdt_id);
CREATE INDEX IF NOT EXISTS idx_fdt_retest_links_project ON public.fdt_retest_links (project_id);

-- fdt_corrective_actions
CREATE INDEX IF NOT EXISTS idx_fdt_corrective_actions_record ON public.fdt_corrective_actions (fdt_record_id);
CREATE INDEX IF NOT EXISTS idx_fdt_corrective_actions_project_status ON public.fdt_corrective_actions (project_id, status);
CREATE INDEX IF NOT EXISTS idx_fdt_corrective_actions_assigned_to ON public.fdt_corrective_actions (assigned_to);

-- fdt_attachments
CREATE INDEX IF NOT EXISTS idx_fdt_attachments_record_kind ON public.fdt_attachments (fdt_record_id, attachment_kind);
CREATE INDEX IF NOT EXISTS idx_fdt_attachments_project_id ON public.fdt_attachments (project_id);
CREATE INDEX IF NOT EXISTS idx_fdt_attachments_uploaded_by ON public.fdt_attachments (uploaded_by);

-- fdt_audit_logs
CREATE INDEX IF NOT EXISTS idx_fdt_audit_logs_project_created ON public.fdt_audit_logs (project_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_fdt_audit_logs_record_id ON public.fdt_audit_logs (fdt_record_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_fdt_audit_logs_entity ON public.fdt_audit_logs (entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_fdt_audit_logs_actor ON public.fdt_audit_logs (actor_uid);

-- ============================================================================
-- 5. SECURITY DEFINER RBAC HELPER FUNCTIONS (PREVENT RLS RECURSION)
-- ============================================================================

CREATE OR REPLACE FUNCTION public.is_project_member(p_project_id UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.projects p
        WHERE p.id = p_project_id
          AND p.owner_uid = auth.uid()
    )
    OR EXISTS (
        SELECT 1
        FROM public.project_members pm
        WHERE pm.project_id = p_project_id
          AND pm.user_id = auth.uid()
          AND pm.is_active = TRUE
    );
$$;

CREATE OR REPLACE FUNCTION public.has_project_role(p_project_id UUID, p_roles TEXT[])
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.projects p
        WHERE p.id = p_project_id
          AND p.owner_uid = auth.uid()
          AND 'Administrator' = ANY(p_roles)
    )
    OR EXISTS (
        SELECT 1
        FROM public.project_members pm
        WHERE pm.project_id = p_project_id
          AND pm.user_id = auth.uid()
          AND pm.is_active = TRUE
          AND pm.role = ANY(p_roles)
    );
$$;

CREATE OR REPLACE FUNCTION public.shares_project_with(p_target_user_id UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.project_members pm_self
        JOIN public.project_members pm_other
          ON pm_self.project_id = pm_other.project_id
        WHERE pm_self.user_id = auth.uid()
          AND pm_other.user_id = p_target_user_id
          AND pm_self.is_active = TRUE
          AND pm_other.is_active = TRUE
    );
$$;

-- ============================================================================
-- 6. ROW LEVEL SECURITY (RLS) ENABLE & POLICIES
-- ============================================================================

ALTER TABLE public.profiles               ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.projects               ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.project_members        ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.packages               ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.roads_structures       ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.layer_types            ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.acceptance_criteria    ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.import_batches         ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fdt_records            ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fdt_test_spots         ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fdt_retest_links       ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fdt_corrective_actions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fdt_attachments        ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fdt_audit_logs         ENABLE ROW LEVEL SECURITY;

-- 6.1 profiles
CREATE POLICY profiles_select_self_or_colleague ON public.profiles
    FOR SELECT TO authenticated
    USING (id = auth.uid() OR public.shares_project_with(id));

CREATE POLICY profiles_insert_self ON public.profiles
    FOR INSERT TO authenticated
    WITH CHECK (id = auth.uid());

CREATE POLICY profiles_update_self ON public.profiles
    FOR UPDATE TO authenticated
    USING (id = auth.uid())
    WITH CHECK (id = auth.uid());

CREATE POLICY profiles_delete_self ON public.profiles
    FOR DELETE TO authenticated
    USING (id = auth.uid());

-- 6.2 projects
CREATE POLICY projects_select_member ON public.projects
    FOR SELECT TO authenticated
    USING (public.is_project_member(id));

CREATE POLICY projects_insert_owner ON public.projects
    FOR INSERT TO authenticated
    WITH CHECK (owner_uid = auth.uid());

CREATE POLICY projects_update_admin ON public.projects
    FOR UPDATE TO authenticated
    USING (public.has_project_role(id, ARRAY['Administrator']))
    WITH CHECK (public.has_project_role(id, ARRAY['Administrator']));

CREATE POLICY projects_delete_owner ON public.projects
    FOR DELETE TO authenticated
    USING (owner_uid = auth.uid());

-- 6.3 project_members
CREATE POLICY project_members_select_member ON public.project_members
    FOR SELECT TO authenticated
    USING (public.is_project_member(project_id));

CREATE POLICY project_members_insert_admin ON public.project_members
    FOR INSERT TO authenticated
    WITH CHECK (public.has_project_role(project_id, ARRAY['Administrator']));

CREATE POLICY project_members_update_admin ON public.project_members
    FOR UPDATE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator']))
    WITH CHECK (public.has_project_role(project_id, ARRAY['Administrator']));

CREATE POLICY project_members_delete_admin ON public.project_members
    FOR DELETE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator']));

-- 6.4 packages
CREATE POLICY packages_select_member ON public.packages
    FOR SELECT TO authenticated
    USING (public.is_project_member(project_id));

CREATE POLICY packages_insert_qa_admin ON public.packages
    FOR INSERT TO authenticated
    WITH CHECK (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']));

CREATE POLICY packages_update_qa_admin ON public.packages
    FOR UPDATE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']))
    WITH CHECK (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']));

CREATE POLICY packages_delete_admin ON public.packages
    FOR DELETE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator']));

-- 6.5 roads_structures
CREATE POLICY roads_structures_select_member ON public.roads_structures
    FOR SELECT TO authenticated
    USING (public.is_project_member(project_id));

CREATE POLICY roads_structures_insert_qa_admin ON public.roads_structures
    FOR INSERT TO authenticated
    WITH CHECK (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']));

CREATE POLICY roads_structures_update_qa_admin ON public.roads_structures
    FOR UPDATE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']))
    WITH CHECK (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']));

CREATE POLICY roads_structures_delete_admin ON public.roads_structures
    FOR DELETE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator']));

-- 6.6 layer_types
CREATE POLICY layer_types_select_member ON public.layer_types
    FOR SELECT TO authenticated
    USING (public.is_project_member(project_id));

CREATE POLICY layer_types_insert_qa_admin ON public.layer_types
    FOR INSERT TO authenticated
    WITH CHECK (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']));

CREATE POLICY layer_types_update_qa_admin ON public.layer_types
    FOR UPDATE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']))
    WITH CHECK (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']));

CREATE POLICY layer_types_delete_admin ON public.layer_types
    FOR DELETE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator']));

-- 6.7 acceptance_criteria
CREATE POLICY acceptance_criteria_select_member ON public.acceptance_criteria
    FOR SELECT TO authenticated
    USING (public.is_project_member(project_id));

CREATE POLICY acceptance_criteria_insert_qa_admin ON public.acceptance_criteria
    FOR INSERT TO authenticated
    WITH CHECK (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']));

CREATE POLICY acceptance_criteria_update_qa_admin ON public.acceptance_criteria
    FOR UPDATE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']))
    WITH CHECK (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']));

CREATE POLICY acceptance_criteria_delete_admin ON public.acceptance_criteria
    FOR DELETE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator']));

-- 6.8 import_batches
CREATE POLICY import_batches_select_member ON public.import_batches
    FOR SELECT TO authenticated
    USING (public.is_project_member(project_id));

CREATE POLICY import_batches_insert_qa_admin ON public.import_batches
    FOR INSERT TO authenticated
    WITH CHECK (
        imported_by = auth.uid()
        AND public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer'])
    );

CREATE POLICY import_batches_delete_admin ON public.import_batches
    FOR DELETE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator']));

-- 6.9 fdt_records
CREATE POLICY fdt_records_select_member ON public.fdt_records
    FOR SELECT TO authenticated
    USING (public.is_project_member(project_id));

CREATE POLICY fdt_records_insert_authorized ON public.fdt_records
    FOR INSERT TO authenticated
    WITH CHECK (
        created_by = auth.uid()
        AND archived = FALSE
        AND public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer', 'Site_Engineer'])
    );

CREATE POLICY fdt_records_update_authorized ON public.fdt_records
    FOR UPDATE TO authenticated
    USING (
        public.has_project_role(
            project_id,
            ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer', 'Site_Engineer', 'Laboratory_Coordinator', 'Document_Controller']
        )
    )
    WITH CHECK (
        public.has_project_role(
            project_id,
            ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer', 'Site_Engineer', 'Laboratory_Coordinator', 'Document_Controller']
        )
    );

CREATE POLICY fdt_records_delete_admin ON public.fdt_records
    FOR DELETE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator']));

-- 6.10 fdt_test_spots
CREATE POLICY fdt_test_spots_select_member ON public.fdt_test_spots
    FOR SELECT TO authenticated
    USING (public.is_project_member(project_id));

CREATE POLICY fdt_test_spots_insert_authorized ON public.fdt_test_spots
    FOR INSERT TO authenticated
    WITH CHECK (
        public.has_project_role(
            project_id,
            ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer', 'Site_Engineer', 'Laboratory_Coordinator']
        )
    );

CREATE POLICY fdt_test_spots_update_authorized ON public.fdt_test_spots
    FOR UPDATE TO authenticated
    USING (
        public.has_project_role(
            project_id,
            ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer', 'Site_Engineer', 'Laboratory_Coordinator']
        )
    )
    WITH CHECK (
        public.has_project_role(
            project_id,
            ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer', 'Site_Engineer', 'Laboratory_Coordinator']
        )
    );

CREATE POLICY fdt_test_spots_delete_qa_admin ON public.fdt_test_spots
    FOR DELETE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']));

-- 6.11 fdt_retest_links
CREATE POLICY fdt_retest_links_select_member ON public.fdt_retest_links
    FOR SELECT TO authenticated
    USING (public.is_project_member(project_id));

CREATE POLICY fdt_retest_links_insert_authorized ON public.fdt_retest_links
    FOR INSERT TO authenticated
    WITH CHECK (
        linked_by = auth.uid()
        AND public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer', 'Site_Engineer'])
    );

CREATE POLICY fdt_retest_links_update_qa_admin ON public.fdt_retest_links
    FOR UPDATE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']))
    WITH CHECK (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer']));

CREATE POLICY fdt_retest_links_delete_admin ON public.fdt_retest_links
    FOR DELETE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator']));

-- 6.12 fdt_corrective_actions
CREATE POLICY fdt_corrective_actions_select_member ON public.fdt_corrective_actions
    FOR SELECT TO authenticated
    USING (public.is_project_member(project_id));

CREATE POLICY fdt_corrective_actions_insert_authorized ON public.fdt_corrective_actions
    FOR INSERT TO authenticated
    WITH CHECK (
        created_by = auth.uid()
        AND public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer', 'Site_Engineer'])
    );

CREATE POLICY fdt_corrective_actions_update_authorized ON public.fdt_corrective_actions
    FOR UPDATE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer', 'Site_Engineer']))
    WITH CHECK (public.has_project_role(project_id, ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer', 'Site_Engineer']));

CREATE POLICY fdt_corrective_actions_delete_admin ON public.fdt_corrective_actions
    FOR DELETE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator']));

-- 6.13 fdt_attachments (Protects uploaded lab/original reports from unauthorized deletion)
CREATE POLICY fdt_attachments_select_member ON public.fdt_attachments
    FOR SELECT TO authenticated
    USING (public.is_project_member(project_id));

CREATE POLICY fdt_attachments_insert_authorized ON public.fdt_attachments
    FOR INSERT TO authenticated
    WITH CHECK (
        uploaded_by = auth.uid()
        AND public.has_project_role(
            project_id,
            ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer', 'Site_Engineer', 'Laboratory_Coordinator', 'Document_Controller']
        )
    );

CREATE POLICY fdt_attachments_update_authorized ON public.fdt_attachments
    FOR UPDATE TO authenticated
    USING (
        public.has_project_role(
            project_id,
            ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer', 'Document_Controller']
        )
    )
    WITH CHECK (
        public.has_project_role(
            project_id,
            ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer', 'Document_Controller']
        )
    );

CREATE POLICY fdt_attachments_delete_protected_guard ON public.fdt_attachments
    FOR DELETE TO authenticated
    USING (
        public.has_project_role(project_id, ARRAY['Administrator'])
        OR (
            is_protected = FALSE
            AND attachment_kind NOT IN ('SOFT_COPY_PDF', 'ORIGINAL_HARD_COPY_SCAN', 'LAB_REPORT_PDF')
            AND public.has_project_role(project_id, ARRAY['QA_QC_Manager', 'QA_QC_Engineer'])
        )
    );

-- 6.14 fdt_audit_logs (Append-only immutable audit log)
CREATE POLICY fdt_audit_logs_select_member ON public.fdt_audit_logs
    FOR SELECT TO authenticated
    USING (public.is_project_member(project_id));

CREATE POLICY fdt_audit_logs_insert_member ON public.fdt_audit_logs
    FOR INSERT TO authenticated
    WITH CHECK (
        actor_uid = auth.uid()
        AND public.has_project_role(
            project_id,
            ARRAY['Administrator', 'QA_QC_Manager', 'QA_QC_Engineer', 'Site_Engineer', 'Laboratory_Coordinator', 'Document_Controller']
        )
    );

CREATE POLICY fdt_audit_logs_delete_admin ON public.fdt_audit_logs
    FOR DELETE TO authenticated
    USING (public.has_project_role(project_id, ARRAY['Administrator']));
