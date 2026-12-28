package com.aicareer.careermentor.user;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(length=150, nullable=false)
    private String fullName;
    @Column(length=190, nullable=false, unique=true)
    private String email;
    @JsonIgnore
    @Column(nullable=false)
    private String passwordHash;
    @Column(length=30, nullable=false)
    private String role = "STUDENT";
    @Column(length=30)
    private String phoneNumber;
    @Column(length=150)
    private String collegeName;
    @Column(length=100)
    private String degree;
    @Column(length=100)
    private String branch;
    private Integer graduationYear;
    private Instant createdAt = Instant.now();

    public Long getId(){return id;} public void setId(Long id){this.id=id;}
    public String getFullName(){return fullName;} public void setFullName(String v){fullName=v;}
    public String getEmail(){return email;} public void setEmail(String v){email=v;}
    public String getPasswordHash(){return passwordHash;} public void setPasswordHash(String v){passwordHash=v;}
    public String getRole(){return role;} public void setRole(String v){role=v;}
    public String getPhoneNumber(){return phoneNumber;} public void setPhoneNumber(String v){phoneNumber=v;}
    public String getCollegeName(){return collegeName;} public void setCollegeName(String v){collegeName=v;}
    public String getDegree(){return degree;} public void setDegree(String v){degree=v;}
    public String getBranch(){return branch;} public void setBranch(String v){branch=v;}
    public Integer getGraduationYear(){return graduationYear;} public void setGraduationYear(Integer v){graduationYear=v;}
    public Instant getCreatedAt(){return createdAt;}
}
