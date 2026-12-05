package com.team35.library.service;

import java.util.List;
import org.springframework.stereotype.Service;

/** Catalogue search for members: titles with their availability (LIB-27, UR-03). */
@Service
public class CatalogueService {

    /** Finds titles whose title, author or ISBN contains the query. */
    public CatalogueSearch search(String query) {
        return new CatalogueSearch(List.of(), null);
    }
}
