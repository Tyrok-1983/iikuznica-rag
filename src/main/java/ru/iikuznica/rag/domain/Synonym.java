package ru.iikuznica.rag.domain;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "synonyms")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Synonym {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String slang;

    @Column(nullable = false)
    private String canonical;
}
