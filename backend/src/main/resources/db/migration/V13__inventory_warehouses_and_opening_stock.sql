-- Stage 8C: Warehouse Management, Stock Movement Ledger & Opening Stock

-- A. Non-destructive tenant-safe composite key on inventory_item
ALTER TABLE inventory_item
    ADD CONSTRAINT uq_inv_item_org_id UNIQUE (organization_id, id);

-- B. Warehouses
CREATE TABLE inventory_warehouse (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    code VARCHAR(30) NOT NULL,
    name VARCHAR(150) NOT NULL,
    address VARCHAR(500),
    description VARCHAR(500),
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_inv_wh_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_inv_wh_org_code UNIQUE (organization_id, code)
);

CREATE UNIQUE INDEX uq_inv_wh_org_default
    ON inventory_warehouse(organization_id)
    WHERE is_default = TRUE;

CREATE INDEX idx_inv_wh_org_active ON inventory_warehouse(organization_id, is_active);

-- C. Stock Balances (in item's base unit)
CREATE TABLE inventory_stock_balance (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    item_id UUID NOT NULL,
    warehouse_id UUID NOT NULL,
    quantity_on_hand NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    total_value NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    average_unit_cost NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_inv_bal_org_item_wh UNIQUE (organization_id, item_id, warehouse_id),
    CONSTRAINT fk_inv_bal_item FOREIGN KEY (organization_id, item_id)
        REFERENCES inventory_item(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_inv_bal_wh FOREIGN KEY (organization_id, warehouse_id)
        REFERENCES inventory_warehouse(organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_inv_bal_org_wh ON inventory_stock_balance(organization_id, warehouse_id);

-- D. Immutable Stock Movement Header
CREATE TABLE inventory_stock_movement (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    movement_number VARCHAR(64) NOT NULL,
    movement_type VARCHAR(30) NOT NULL,
    source_type VARCHAR(40) NOT NULL,
    source_id UUID,
    movement_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'POSTED',
    reversal_of_movement_id UUID,
    reversed_by_movement_id UUID,
    journal_entry_id UUID REFERENCES journal_entry(id) ON DELETE SET NULL,
    notes VARCHAR(500),
    created_by UUID,
    posted_by UUID,
    posted_at TIMESTAMP WITH TIME ZONE,
    reversed_by UUID,
    reversed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_inv_mov_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_inv_mov_org_num UNIQUE (organization_id, movement_number),
    CONSTRAINT chk_inv_mov_type CHECK (movement_type IN (
        'OPENING_STOCK', 'PURCHASE_RECEIPT', 'SALES_ISSUE',
        'PURCHASE_RETURN', 'SALES_RETURN', 'WAREHOUSE_TRANSFER',
        'STOCK_ADJUSTMENT', 'REVERSAL'
    )),
    CONSTRAINT chk_inv_mov_status CHECK (status IN ('DRAFT', 'POSTED', 'REVERSED'))
);

CREATE UNIQUE INDEX uq_inv_mov_org_source
    ON inventory_stock_movement(organization_id, source_type, source_id)
    WHERE source_id IS NOT NULL AND status = 'POSTED' AND movement_type <> 'REVERSAL';

CREATE INDEX idx_inv_mov_org_date ON inventory_stock_movement(organization_id, movement_date DESC);

-- E. Immutable Stock Movement Lines
CREATE TABLE inventory_stock_movement_line (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    movement_id UUID NOT NULL,
    line_number INT NOT NULL,
    item_id UUID NOT NULL,
    warehouse_id UUID NOT NULL,
    direction VARCHAR(10) NOT NULL,
    quantity NUMERIC(19, 4) NOT NULL,
    unit_cost NUMERIC(19, 4) NOT NULL,
    total_value NUMERIC(19, 4) NOT NULL,
    source_line_id UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_inv_mov_line_org_id UNIQUE (organization_id, id),
    CONSTRAINT chk_inv_mov_line_dir CHECK (direction IN ('IN', 'OUT')),
    CONSTRAINT chk_inv_mov_line_qty CHECK (quantity > 0),
    CONSTRAINT chk_inv_mov_line_cost CHECK (unit_cost >= 0 AND total_value >= 0),
    CONSTRAINT fk_inv_mov_line_mov FOREIGN KEY (organization_id, movement_id)
        REFERENCES inventory_stock_movement(organization_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_inv_mov_line_item FOREIGN KEY (organization_id, item_id)
        REFERENCES inventory_item(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_inv_mov_line_wh FOREIGN KEY (organization_id, warehouse_id)
        REFERENCES inventory_warehouse(organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_inv_mov_line_item_wh ON inventory_stock_movement_line(organization_id, item_id, warehouse_id);

-- F. Concurrency-Safe Movement Numbering Sequence
CREATE TABLE inventory_movement_sequence (
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    fiscal_year INT NOT NULL,
    last_sequence_number BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (organization_id, fiscal_year)
);

-- G. FIFO Cost Layers
CREATE TABLE inventory_cost_layer (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    item_id UUID NOT NULL,
    warehouse_id UUID NOT NULL,
    source_movement_id UUID NOT NULL,
    source_movement_line_id UUID NOT NULL,
    received_date DATE NOT NULL,
    original_quantity NUMERIC(19, 4) NOT NULL,
    remaining_quantity NUMERIC(19, 4) NOT NULL,
    unit_cost NUMERIC(19, 4) NOT NULL,
    total_value NUMERIC(19, 4) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_inv_layer_qty CHECK (original_quantity > 0 AND remaining_quantity >= 0 AND remaining_quantity <= original_quantity),
    CONSTRAINT chk_inv_layer_cost CHECK (unit_cost >= 0 AND total_value >= 0),
    CONSTRAINT fk_inv_layer_item FOREIGN KEY (organization_id, item_id)
        REFERENCES inventory_item(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_inv_layer_wh FOREIGN KEY (organization_id, warehouse_id)
        REFERENCES inventory_warehouse(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_inv_layer_mov FOREIGN KEY (organization_id, source_movement_id)
        REFERENCES inventory_stock_movement(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_inv_layer_line FOREIGN KEY (organization_id, source_movement_line_id)
        REFERENCES inventory_stock_movement_line(organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_inv_layer_fifo ON inventory_cost_layer(organization_id, item_id, warehouse_id, received_date ASC, created_at ASC);

-- H. Opening Stock Documents
CREATE TABLE inventory_opening_stock (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    reference_number VARCHAR(64) NOT NULL,
    item_id UUID NOT NULL,
    warehouse_id UUID NOT NULL,
    unit_id UUID NOT NULL,
    entered_quantity NUMERIC(19, 4) NOT NULL,
    base_quantity NUMERIC(19, 4) NOT NULL,
    unit_cost NUMERIC(19, 4) NOT NULL,
    total_value NUMERIC(19, 4) NOT NULL,
    opening_date DATE NOT NULL,
    financial_year_id UUID REFERENCES financial_year(id) ON DELETE SET NULL,
    accounting_period_id UUID REFERENCES accounting_period(id) ON DELETE SET NULL,
    equity_account_id UUID NOT NULL REFERENCES chart_of_accounts(id) ON DELETE RESTRICT,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    stock_movement_id UUID,
    reversal_movement_id UUID,
    journal_entry_id UUID REFERENCES journal_entry(id) ON DELETE SET NULL,
    reversal_journal_entry_id UUID REFERENCES journal_entry(id) ON DELETE SET NULL,
    notes VARCHAR(500),
    created_by UUID,
    posted_by UUID,
    posted_at TIMESTAMP WITH TIME ZONE,
    reversed_by UUID,
    reversed_at TIMESTAMP WITH TIME ZONE,
    reversal_reason VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_inv_open_stock_ref UNIQUE (organization_id, reference_number),
    CONSTRAINT chk_inv_open_stock_qty CHECK (entered_quantity > 0 AND base_quantity > 0),
    CONSTRAINT chk_inv_open_stock_cost CHECK (unit_cost >= 0 AND total_value >= 0),
    CONSTRAINT chk_inv_open_stock_status CHECK (status IN ('DRAFT', 'POSTED', 'REVERSED', 'CANCELLED')),
    CONSTRAINT fk_inv_open_item FOREIGN KEY (organization_id, item_id)
        REFERENCES inventory_item(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_inv_open_wh FOREIGN KEY (organization_id, warehouse_id)
        REFERENCES inventory_warehouse(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_inv_open_unit FOREIGN KEY (organization_id, unit_id)
        REFERENCES inventory_unit(organization_id, id) ON DELETE RESTRICT
);

CREATE UNIQUE INDEX uq_inv_open_stock_active
    ON inventory_opening_stock(organization_id, item_id, warehouse_id)
    WHERE status IN ('DRAFT', 'POSTED');

CREATE INDEX idx_inv_open_stock_org_status ON inventory_opening_stock(organization_id, status, opening_date DESC);
