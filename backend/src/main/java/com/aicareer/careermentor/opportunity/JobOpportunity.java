package com.aicareer.careermentor.opportunity;
import jakarta.persistence.*;

@Entity @Table(name="job_opportunities")
public class JobOpportunity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private String title;
    private String company;
    private String location;
    private String typeName="General";
    @Column(length=2000) private String description;
    private boolean active=true;
    public JobOpportunity(){}
    public JobOpportunity(String title,String company,String typeName){this.title=title;this.company=company;this.typeName=typeName;}
    public Long getId(){return id;} public String getTitle(){return title;} public String getCompany(){return company;} public String getLocation(){return location;} public String getTypeName(){return typeName;} public String getDescription(){return description;} public boolean isActive(){return active;}
}
