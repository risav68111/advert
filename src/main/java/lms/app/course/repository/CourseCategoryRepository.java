package lms.app.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import lms.app.course.entity.CourseCategoryEntity;

public interface CourseCategoryRepository extends JpaRepository<CourseCategoryEntity, Long> {

}
