package com.upc.quadrapp.parkingconfiguration.interfaces.rest;

import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/** {@code Location} of a created resource, absolute and relative to the current request's host. */
final class Locations {

    private Locations() {
    }

    static URI of(String pathTemplate, Object... uriVariables) {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .path(pathTemplate)
                .buildAndExpand(uriVariables)
                .toUri();
    }
}
