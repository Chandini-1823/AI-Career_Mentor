package com.aicareer.careermentor.resource;
import jakarta.persistence.*;

@Entity @Table(name="learning_resources")
public class LearningResource {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private String title;
    private String provider;
    private String url;
    private String skill;
    private boolean active=true;
    public Long getId(){return id;} public String getTitle(){return title;} public void setTitle(String v){title=v;}
    public String getProvider(){return provider;} public void setProvider(String v){provider=v;}
    public String getUrl(){return url;} public void setUrl(String v){url=v;}
    public String getSkill(){return skill;} public void setSkill(String v){skill=v;}
    public boolean isActive(){return active;} public void setActive(boolean v){active=v;}
}
