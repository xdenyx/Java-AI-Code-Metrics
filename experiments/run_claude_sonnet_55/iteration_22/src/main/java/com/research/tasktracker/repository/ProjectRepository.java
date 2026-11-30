package com.research.tasktracker.repository;

import com.research.tasktracker.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    List<Project> findByNameIgnoreCase(String name);
}
