package com.aicareer.careermentor.roadmap;

import com.aicareer.careermentor.user.User;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name="career_roadmaps")
public class CareerRoadmap {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) private User student;
    @Column(nullable=false) private String title;
    private String targetRole;
    private Instant createdAt=Instant.now();
    @OneToMany(mappedBy="roadmap", cascade=CascadeType.ALL, orphanRemoval=true)
    @OrderBy("id ASC")
    private List<RoadmapItem> items=new ArrayList<>();
    public Long getId(){return id;} public User getStudent(){return student;} public void setStudent(User v){student=v;}
    public String getTitle(){return title;} public void setTitle(String v){title=v;}
    public String getTargetRole(){return targetRole;} public void setTargetRole(String v){targetRole=v;}
    public Instant getCreatedAt(){return createdAt;} public List<RoadmapItem> getItems(){return items;}
}
