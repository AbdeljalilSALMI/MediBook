package com.medibook.exception;

public class AccountStateException extends RuntimeException {
    public AccountStateException() { super("Cette action n'est plus possible : actualisez la liste."); }
}
