package com.team35.library.domain;

/** A physical copy of an item, identified by its barcode. */
public class Copy {

    private Item item;
    private String barcode;
    private CopyState state;

    public Copy(Item item, String barcode) {
        this.item = item;
        this.barcode = barcode;
        this.state = CopyState.AVAILABLE;
    }

    public Item getItem() {
        return item;
    }

    public String getBarcode() {
        return barcode;
    }

    public CopyState getState() {
        return state;
    }
}
