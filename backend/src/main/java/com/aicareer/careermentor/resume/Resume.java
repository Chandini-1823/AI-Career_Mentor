package com.aicareer.careermentor.resume;

import com.aicareer.careermentor.user.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="resumes")
public class Resume {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) @JoinColumn(name="user_id") private User user;
    private String originalFilename;
    @Column(length=100000) private String extractedText;
    private Instant uploadedAt=Instant.now();
    public Long getId(){return id;} public void setId(Long v){id=v;}
    public User getUser(){return user;} public void setUser(User v){user=v;}
    public String getOriginalFilename(){return originalFilename;} public void setOriginalFilename(String v){originalFilename=v;}
    public String getExtractedText(){return extractedText;} public void setExtractedText(String v){extractedText=v;}
    public Instant getUploadedAt(){return uploadedAt;}
}
