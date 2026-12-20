
package com.mess.Controller;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import jakarta.servlet.http.HttpServletRequest;

@ControllerAdvice
public class GlobalModelAdvice {

    @ModelAttribute("_csrf")
    public Object csrfToken(HttpServletRequest request) {
        return request.getAttribute("_csrf");
    }
}
