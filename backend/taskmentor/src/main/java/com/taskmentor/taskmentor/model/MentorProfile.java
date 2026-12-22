package com.taskmentor.taskmentor.model;


import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.enums.Standing;
import com.taskmentor.taskmentor.exception.ConflictException;
import jakarta.persistence.*;

import com.taskmentor.taskmentor.model.Task;

import java.io.Serializable;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Entity
@Table(name = "mentors")
public class MentorProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "mentor_id", nullable = false, updatable = false)
    private Long mentorId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "user_id", unique = true)
    private User user;

    @OneToMany(mappedBy = "mentor", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Task> tasks = new ArrayList<>();

    @Column(name = "first_name")
    private String firstName;

    @Column (name = "last_name")
    private String lastName;

    private String bio;

    @Column(name = "role_title")
    private String roleTitle;

    private String company;

    @Column(name = "yrs_exp")
    private String yrsExp;

    private String industries;
    private String expertise;

    @Column(name = "photo_url")
    private String photoUrl;

    @Enumerated(EnumType.STRING)
    private Standing standing;

    private String major;

    @Column(name = "grad_year")
    private Integer gradYear;

    private String department;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status")
    private ApprovalStatus approvalStatus;

    @Column(name = "refusal_reason")
    private String refusalReason;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    public MentorProfile() {

    }

    public Long getMentorId() {
        return mentorId;
    }

    public void setMentorId(Long mentorId) {
        this.mentorId = mentorId;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public List<Task> getTasks() {
        return tasks;
    }

    public void setTasks(List<Task> tasks) {
        this.tasks = tasks;
    }

    public String getFullName() {
        return Stream.of(firstName, lastName).filter(part -> part != null && !part.isBlank())
                .collect(Collectors.joining(" "));
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public String getRoleTitle() {
        return roleTitle;
    }

    public void setRoleTitle(String roleTitle) {
        this.roleTitle = roleTitle;
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public String getYrsExp() {
        return yrsExp;
    }

    public void setYrsExp(String yrsExp) {
        this.yrsExp = yrsExp;
    }

    public String getIndustries() {
        return industries;
    }

    public void setIndustries(String industries) {
        this.industries = industries;
    }

    public String getExpertise() {
        return expertise;
    }

    public void setExpertise(String expertise) {
        this.expertise = expertise;
    }

    public String getPhotoUrl() {
        return photoUrl;
    }

    public void setPhotoUrl(String photoUrl) {
        this.photoUrl = photoUrl;
    }

    public Standing getStanding() {
        return standing;
    }

    public String getMajor() {
        return major;
    }

    public void setMajor(String major) {
        this.major = major;
    }

    public Integer getGradYear() {
        return gradYear;
    }

    public void setGradYear(Integer gradYear) {
        this.gradYear = gradYear;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public ApprovalStatus getApprovalStatus() {
        return approvalStatus;
    }

    public String getRefusalReason() {
        return refusalReason;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public void submit(Standing requested, String refusalReasonSeen, Instant now) {
        if (approvalStatus == ApprovalStatus.APPROVED) {
            if (requested != standing) {
                throw new ConflictException("Ask an admin to change your standing");
            }
        } else if (approvalStatus == ApprovalStatus.REMOVED) {
            throw removedConflict();
        } else if (approvalStatus != ApprovalStatus.WAITING) {
            if (approvalStatus == ApprovalStatus.REFUSED && !refusalReason.equals(refusalReasonSeen)) {
                throw new ConflictException(
                        "An admin has refused your profile since you opened this page. Read why, then send it again");
            }
            approvalStatus = ApprovalStatus.WAITING;
            refusalReason = null;
            submittedAt = now;
        }
        setStanding(requested);
    }

    private void setStanding(Standing newStanding) {
        standing = newStanding;
        if (newStanding != Standing.STUDENT) {
            major = null;
            gradYear = null;
        }
        if (newStanding != Standing.PROFESSOR) {
            department = null;
        }
        if (newStanding != Standing.PROFESSIONAL) {
            roleTitle = null;
            company = null;
        }
    }

    public void approve(Standing standingSeen, Long adminId, Instant now) {
        if (approvalStatus == ApprovalStatus.APPROVED) {
            return;
        }
        if (approvalStatus == ApprovalStatus.REFUSED) {
            throw new ConflictException("This mentor was refused. They need to send their profile again first");
        }
        if (approvalStatus == ApprovalStatus.REMOVED) {
            throw new ConflictException("This mentor was removed. Restore them instead");
        }
        if (standing != standingSeen) {
            throw new ConflictException("This mentor changed their standing since you opened the page. Check it again");
        }
        approvalStatus = ApprovalStatus.APPROVED;
        recordReview(adminId, now);
    }

    public void refuse(String reason, Long adminId, Instant now) {
        if (approvalStatus != ApprovalStatus.WAITING) {
            throw new ConflictException("Only a mentor who is waiting for approval can be refused");
        }
        approvalStatus = ApprovalStatus.REFUSED;
        refusalReason = reason;
        recordReview(adminId, now);
    }

    public void remove(String reason, Long adminId, Instant now) {
        if (approvalStatus != ApprovalStatus.APPROVED) {
            throw new ConflictException("Only an approved mentor can be removed");
        }
        approvalStatus = ApprovalStatus.REMOVED;
        refusalReason = reason;
        recordReview(adminId, now);
    }

    public void restore(Long adminId, Instant now) {
        if (approvalStatus != ApprovalStatus.REMOVED) {
            throw new ConflictException("Only a removed mentor can be restored");
        }
        approvalStatus = ApprovalStatus.APPROVED;
        refusalReason = null;
        recordReview(adminId, now);
    }

    public void changeStanding(Standing newStanding, Long adminId, Instant now) {
        if (approvalStatus != ApprovalStatus.APPROVED) {
            throw new ConflictException("Only an approved mentor's standing can be changed here");
        }
        setStanding(newStanding);
        recordReview(adminId, now);
    }

    private void recordReview(Long adminId, Instant now) {
        reviewedBy = adminId;
        reviewedAt = now;
    }

    public void requireNotRemoved() {
        if (approvalStatus == ApprovalStatus.REMOVED) {
            throw removedConflict();
        }
    }

    public void requireApproved() {
        requireNotRemoved();
        if (approvalStatus != ApprovalStatus.APPROVED) {
            throw new ConflictException("You can do this once an admin has approved your profile");
        }
    }

    private static ConflictException removedConflict() {
        return new ConflictException("You've been removed as a mentor");
    }

    @Override
    public String toString() {
        return "MentorProfile{" +
                "MentorId" + mentorId +
                "First Name" + firstName + '\'' +
                "Last Name" + lastName + '\'' +
                "Bio" + bio + '\'' +
                "RoleTitle" + roleTitle + '\'' +
                "Company" + company + '\'' +
                "YearsExp" + yrsExp + '\'' +
                "Industries" + industries + '\'' +
                "Expertise" + expertise + '\''+
                '}';

    }
}