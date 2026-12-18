package com.clinicq.model;

import jakarta.persistence.*;

@Entity
@Table(name = "doctors")
public class Doctor {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 100)
  private String name;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private Specialty specialty;

  @Column(name = "consultation_fee", nullable = false)
  private int consultationFee;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }

  public String getName() { return name; }
  public void setName(String name) { this.name = name; }

  public Specialty getSpecialty() { return specialty; }
  public void setSpecialty(Specialty specialty) { this.specialty = specialty; }

  public int getConsultationFee() { return consultationFee; }
  public void setConsultationFee(int consultationFee) { this.consultationFee = consultationFee; }
}
