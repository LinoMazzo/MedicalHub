package com.medicalhub.core.exception;
/**
* Eccezione sollevata quando un'operazione non è ammessa nello stato corrente del piano.
*/
public class InvalidPlanStateException extends RuntimeException {
   private static final long serialVersionUID = 1L;
   public InvalidPlanStateException(String message) {
       super(message);
   }
}
