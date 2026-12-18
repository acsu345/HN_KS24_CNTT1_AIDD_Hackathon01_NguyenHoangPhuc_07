package com.clinicq.repository;

import com.clinicq.model.Doctor;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {
  List<Doctor> findAllByOrderByIdAsc();
}
