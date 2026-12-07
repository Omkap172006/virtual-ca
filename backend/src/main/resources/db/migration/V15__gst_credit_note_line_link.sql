-- Stage 8E.2: Link GST Credit Note Lines to Original GST Document Lines

ALTER TABLE gst_document_line
    ADD COLUMN original_document_line_id UUID REFERENCES gst_document_line(id) ON DELETE RESTRICT;

CREATE INDEX idx_gst_doc_line_orig_line ON gst_document_line(original_document_line_id);
