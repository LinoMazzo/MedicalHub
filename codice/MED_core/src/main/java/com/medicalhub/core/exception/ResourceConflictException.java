package com.medicalhub.core.exception;
/**
* Eccezione sollevata in caso di conflitto di disponibilità (fisioterapista, risorsa o paziente).
*/
public class ResourceConflictException extends RuntimeException {
   private static final long serialVersionUID = 1L;
   public ResourceConflictException(String message) {
       super(message);
   }
}

