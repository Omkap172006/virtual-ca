package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstDocumentLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface GstDocumentLineRepository extends JpaRepository<GstDocumentLine, UUID> {
    List<GstDocumentLine> findByDocumentIdOrderByLineNumberAsc(UUID documentId);
}
