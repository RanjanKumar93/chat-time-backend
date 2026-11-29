package com.ranjan.docuquery.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "uploaded_files")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UploadedFile {

    @Id
    private String docId;
    private String fileName;
    private LocalDateTime uploadedAt;

    // FIXES HIBERNATE TRAPS: Explicitly isolates equals and hashCode strictly to the business ID column
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        UploadedFile that = (UploadedFile) o;
        return Objects.equals(docId, that.docId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(docId);
    }

    // FIXES PERFORMANCE TRAPS: Custom override drops raw object pointer recursive leaks
    @Override
    public String toString() {
        return "UploadedFile{" +
                "docId='" + docId + '\'' +
                ", fileName='" + fileName + '\'' +
                ", uploadedAt=" + uploadedAt +
                '}';
    }
}