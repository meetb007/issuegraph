package com.example.issuegraph.repository;

import com.example.issuegraph.entity.Project;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectRepository extends JpaRepository<Project, Long> {
    List<Project> findByIdIn(Collection<Long> ids);
}
