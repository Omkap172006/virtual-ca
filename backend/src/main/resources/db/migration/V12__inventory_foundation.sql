-- Stage 8B: Inventory Foundation (Settings, Categories, Units, Unit Conversions, Item Master)

CREATE TABLE inventory_settings (
    organization_id UUID PRIMARY KEY REFERENCES organization(id) ON DELETE CASCADE,
    costing_method VARCHAR(30) NOT NULL DEFAULT 'WEIGHTED_AVERAGE',
    allow_negative_stock BOOLEAN NOT NULL DEFAULT FALSE,
    default_inventory_account_id UUID REFERENCES chart_of_accounts(id) ON DELETE SET NULL,
    default_cogs_account_id UUID REFERENCES chart_of_accounts(id) ON DELETE SET NULL,
    default_adjustment_account_id UUID REFERENCES chart_of_accounts(id) ON DELETE SET NULL,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_inv_settings_costing CHECK (costing_method IN ('WEIGHTED_AVERAGE', 'FIFO'))
);

CREATE TABLE inventory_category (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    parent_category_id UUID,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_inv_cat_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_inv_cat_org_name UNIQUE (organization_id, name),
    CONSTRAINT chk_inv_cat_no_self_parent CHECK (parent_category_id IS NULL OR parent_category_id <> id),
    CONSTRAINT fk_inv_cat_parent FOREIGN KEY (organization_id, parent_category_id)
        REFERENCES inventory_category(organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_inv_cat_org_active ON inventory_category(organization_id, is_active);
CREATE INDEX idx_inv_cat_parent ON inventory_category(organization_id, parent_category_id);

CREATE TABLE inventory_unit (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(300),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_inv_unit_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_inv_unit_org_code UNIQUE (organization_id, code)
);

CREATE INDEX idx_inv_unit_org_active ON inventory_unit(organization_id, is_active);

CREATE TABLE inventory_unit_conversion (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    from_unit_id UUID NOT NULL,
    to_unit_id UUID NOT NULL,
    conversion_factor NUMERIC(19, 6) NOT NULL,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_inv_conv_positive CHECK (conversion_factor > 0),
    CONSTRAINT chk_inv_conv_diff_units CHECK (from_unit_id <> to_unit_id),
    CONSTRAINT uq_inv_conv_org_pair UNIQUE (organization_id, from_unit_id, to_unit_id),
    CONSTRAINT fk_inv_conv_from_unit FOREIGN KEY (organization_id, from_unit_id)
        REFERENCES inventory_unit(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_inv_conv_to_unit FOREIGN KEY (organization_id, to_unit_id)
        REFERENCES inventory_unit(organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_inv_conv_org ON inventory_unit_conversion(organization_id);

CREATE TABLE inventory_item (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    sku VARCHAR(64),
    name VARCHAR(255) NOT NULL,
    description VARCHAR(1000),
    item_type VARCHAR(20) NOT NULL,
    category_id UUID,
    base_unit_id UUID NOT NULL,
    hsn_sac_code VARCHAR(16),
    default_tax_rate_id UUID REFERENCES gst_tax_rates(id) ON DELETE SET NULL,
    purchase_price NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    selling_price NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    reorder_level NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    inventory_account_id UUID REFERENCES chart_of_accounts(id) ON DELETE SET NULL,
    cogs_account_id UUID REFERENCES chart_of_accounts(id) ON DELETE SET NULL,
    sales_account_id UUID REFERENCES chart_of_accounts(id) ON DELETE SET NULL,
    purchase_account_id UUID REFERENCES chart_of_accounts(id) ON DELETE SET NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_inv_item_type CHECK (item_type IN ('STOCK', 'NON_STOCK', 'SERVICE')),
    CONSTRAINT chk_inv_item_prices CHECK (purchase_price >= 0 AND selling_price >= 0 AND reorder_level >= 0),
    CONSTRAINT fk_inv_item_category FOREIGN KEY (organization_id, category_id)
        REFERENCES inventory_category(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_inv_item_base_unit FOREIGN KEY (organization_id, base_unit_id)
        REFERENCES inventory_unit(organization_id, id) ON DELETE RESTRICT
);

CREATE UNIQUE INDEX uq_inv_item_org_sku ON inventory_item(organization_id, LOWER(sku)) WHERE sku IS NOT NULL;
CREATE INDEX idx_inv_item_org_active ON inventory_item(organization_id, is_active);
CREATE INDEX idx_inv_item_org_type ON inventory_item(organization_id, item_type);
CREATE INDEX idx_inv_item_org_cat ON inventory_item(organization_id, category_id);
CREATE INDEX idx_inv_item_org_name ON inventory_item(organization_id, LOWER(name));
