package com.ranjan.eatime.repository;

import com.ranjan.eatime.entity.UploadedFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UploadedFileRepository extends JpaRepository<UploadedFile, String> {
    // Keep it empty! Native inheritance handles everything.
}