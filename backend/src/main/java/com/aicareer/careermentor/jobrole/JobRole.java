package com.aicareer.careermentor.jobrole;

import jakarta.persistence.*;

@Entity
@Table(name="job_roles")
public class JobRole {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(length=150, nullable=false, unique=true)
    private String name;
    @Column(length=2000)
    private String description;
    private boolean active=true;

    public JobRole(){}
    public JobRole(String name,String description){this.name=name;this.description=description;}
    public Long getId(){return id;} public void setId(Long id){this.id=id;}
    public String getName(){return name;} public void setName(String v){name=v;}
    public String getDescription(){return description;} public void setDescription(String v){description=v;}
    public boolean isActive(){return active;} public void setActive(boolean v){active=v;}
}
