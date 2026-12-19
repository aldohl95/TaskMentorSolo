package com.taskmentor.taskmentor.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "subjects")
public class Subject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "subject_id")
    private Long subjectId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private boolean retired;

    protected Subject() {
    }

    public Subject(String name) {
        this.name = name;
    }

    public Long getSubjectId() {
        return subjectId;
    }

    public String getName() {
        return name;
    }

    public boolean isRetired() {
        return retired;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setRetired(boolean retired) {
        this.retired = retired;
    }
}
