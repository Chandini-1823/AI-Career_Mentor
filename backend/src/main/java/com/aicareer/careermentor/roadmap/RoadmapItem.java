package com.aicareer.careermentor.roadmap;

import jakarta.persistence.*;

@Entity
@Table(name="roadmap_items")
public class RoadmapItem {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) @JoinColumn(name="roadmap_id") private CareerRoadmap roadmap;
    private String phase;
    @Column(nullable=false) private String topic;
    @Column(length=2000) private String description;
    @Column(length=30)
    private String priority;
    @Column(length=100)
    private String estimatedDuration;
    @Column(length=1000) private String learningResource;
    @Column(length=2000) private String practicalTask;
    @Column(length=2000) private String miniProject;
    private boolean completed=false;
    public Long getId(){return id;} public CareerRoadmap getRoadmap(){return roadmap;} public void setRoadmap(CareerRoadmap v){roadmap=v;}
    public String getPhase(){return phase;} public void setPhase(String v){phase=v;}
    public String getTopic(){return topic;} public void setTopic(String v){topic=v;}
    public String getDescription(){return description;} public void setDescription(String v){description=v;}
    public String getPriority(){return priority;} public void setPriority(String v){priority=v;}
    public String getEstimatedDuration(){return estimatedDuration;} public void setEstimatedDuration(String v){estimatedDuration=v;}
    public String getLearningResource(){return learningResource;} public void setLearningResource(String v){learningResource=v;}
    public String getPracticalTask(){return practicalTask;} public void setPracticalTask(String v){practicalTask=v;}
    public String getMiniProject(){return miniProject;} public void setMiniProject(String v){miniProject=v;}
    public boolean isCompleted(){return completed;} public void setCompleted(boolean v){completed=v;}
}
