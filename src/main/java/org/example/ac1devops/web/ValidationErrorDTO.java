package org.example.ac1devops.web;

import java.util.Map;

/** Corpo do 400 de validacao: {@code errors} associa cada campo ou parametro ao seu problema. */
public record ValidationErrorDTO(String message, Map<String, String> errors) {
}
