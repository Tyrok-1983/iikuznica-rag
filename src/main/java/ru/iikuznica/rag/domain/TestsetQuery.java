package ru.iikuznica.rag.domain;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "testset_queries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TestsetQuery {

    @Id
    @Column(name = "query_id")
    private Integer queryId;

    @Column(nullable = false)
    private String query;

    @Column(name = "expected_category", nullable = false)
    private String expectedCategory;

    @Column(nullable = false)
    private String type;
}
