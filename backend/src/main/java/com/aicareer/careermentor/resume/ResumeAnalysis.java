package com.aicareer.careermentor.resume;

import com.aicareer.careermentor.user.User;
import jakarta.persistence.*;

@Entity
@Table(name="resume_analyses")
public class ResumeAnalysis {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) private Resume resume;
    @ManyToOne(optional=false) private User user;
    private String targetRole;
    @Column(length=100000) private String resultJson;
    public Long getId(){return id;} public void setId(Long v){id=v;}
    public Resume getResume(){return resume;} public void setResume(Resume v){resume=v;}
    public User getUser(){return user;} public void setUser(User v){user=v;}
    public String getTargetRole(){return targetRole;} public void setTargetRole(String v){targetRole=v;}
    public String getResultJson(){return resultJson;} public void setResultJson(String v){resultJson=v;}
}
