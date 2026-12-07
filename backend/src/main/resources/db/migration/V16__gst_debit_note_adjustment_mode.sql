-- Stage 8E.5: Distinguish VALUE_ONLY vs QUANTITY_ADDITION on GST Debit Note lines

ALTER TABLE gst_document_line
    ADD COLUMN debit_adjustment_mode VARCHAR(30)
    CHECK (debit_adjustment_mode IS NULL OR debit_adjustment_mode IN ('VALUE_ONLY', 'QUANTITY_ADDITION'));
