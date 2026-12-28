package com.aicareer.careermentor.opportunity;

import com.aicareer.careermentor.user.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="saved_opportunities", uniqueConstraints=@UniqueConstraint(columnNames={"user_id","opportunity_id"}))
public class SavedOpportunity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) @JoinColumn(name="user_id") private User user;
    @ManyToOne(optional=false) @JoinColumn(name="opportunity_id") private JobOpportunity opportunity;
    private Instant savedAt=Instant.now();
    public Long getId(){return id;} public User getUser(){return user;} public void setUser(User v){user=v;}
    public JobOpportunity getOpportunity(){return opportunity;} public void setOpportunity(JobOpportunity v){opportunity=v;}
    public Instant getSavedAt(){return savedAt;}
}
