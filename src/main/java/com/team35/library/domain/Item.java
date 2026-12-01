package com.team35.library.domain;

/** A catalogue title (one record per ISBN). */
public class Item {

    private String isbn;
    private String title;
    private String author;

    public Item(String isbn, String title, String author) {
        this.isbn = isbn;
        this.title = title;
        this.author = author;
    }

    public String getIsbn() {
        return isbn;
    }

    public String getTitle() {
        return title;
    }

    public String getAuthor() {
        return author;
    }
}
