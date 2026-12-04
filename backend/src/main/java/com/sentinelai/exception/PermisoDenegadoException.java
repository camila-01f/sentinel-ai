package com.sentinelai.exception;

/** 403: el usuario está autenticado, pero su rol no permite la operación. */
public class PermisoDenegadoException extends RuntimeException {
    public PermisoDenegadoException(String mensaje) {
        super(mensaje);
    }
}
