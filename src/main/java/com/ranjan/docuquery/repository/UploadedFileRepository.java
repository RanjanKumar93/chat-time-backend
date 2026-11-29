package com.ranjan.docuquery.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.ranjan.docuquery.entity.UploadedFile;

@Repository
public interface UploadedFileRepository extends JpaRepository<UploadedFile, String> {
    // Keep it empty! Native inheritance handles everything.
}