-- Stage 8E.1: Link GST Document Lines to Inventory Items, Warehouses, and Units

ALTER TABLE gst_document_line
    ADD COLUMN item_id UUID REFERENCES inventory_item(id) ON DELETE RESTRICT,
    ADD COLUMN warehouse_id UUID REFERENCES inventory_warehouse(id) ON DELETE RESTRICT,
    ADD COLUMN unit_id UUID REFERENCES inventory_unit(id) ON DELETE RESTRICT;

CREATE INDEX idx_gst_doc_line_item_wh ON gst_document_line(item_id, warehouse_id);
