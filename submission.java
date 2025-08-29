package com.bfh.qualifier.model;

import jakarta.persistence.*;
import lombok.*;

@Entity @Getter @Setter @NoArgsConstructor
@AllArgsConstructor @Builder
public class Submission {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String regNo;

  @Column(length = 4000)
  private String finalQuery;

  public static Submission of(String regNo, String finalQuery) {
    return Submission.builder().regNo(regNo).finalQuery(finalQuery).build();
  }
}

// SubmissionRepo.java
package com.bfh.qualifier.repo;
import com.bfh.qualifier.model.Submission;
import org.springframework.data.jpa.repository.JpaRepository;
public interface SubmissionRepo extends JpaRepository<Submission, Long> {}
