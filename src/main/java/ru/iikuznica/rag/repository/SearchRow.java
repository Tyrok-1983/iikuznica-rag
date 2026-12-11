package ru.iikuznica.rag.repository;

import org.springframework.stereotype.Repository;

/**
 * Проекция строки поисковой выдачи: SKU и скор источника.
 */
public interface SearchRow {

    String getSku();

    double getScore();
}
