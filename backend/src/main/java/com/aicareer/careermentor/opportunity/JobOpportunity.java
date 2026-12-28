package com.aicareer.careermentor.opportunity;
import jakarta.persistence.*;

@Entity @Table(name="job_opportunities")
public class JobOpportunity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private String title;
    private String company;
    private String location;
    @Column(length=50)
    private String typeName="General";
    @Column(length=2000) private String description;
    private boolean active=true;
    public JobOpportunity(){}
    public JobOpportunity(String title,String company,String typeName){this.title=title;this.company=company;this.typeName=typeName;}
    public Long getId(){return id;}
    public String getTitle(){return title;} public void setTitle(String v){title=v;}
    public String getCompany(){return company;} public void setCompany(String v){company=v;}
    public String getLocation(){return location;} public void setLocation(String v){location=v;}
    public String getTypeName(){return typeName;} public void setTypeName(String v){typeName=v;}
    public String getDescription(){return description;} public void setDescription(String v){description=v;}
    public boolean isActive(){return active;} public void setActive(boolean v){active=v;}
}
