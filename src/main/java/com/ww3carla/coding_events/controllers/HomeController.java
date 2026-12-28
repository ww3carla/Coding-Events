package com.ww3carla.coding_events.controllers;

import com.ww3carla.coding_events.models.RegistrationRequest;
import com.ww3carla.coding_events.models.dto.UserDto;
import com.ww3carla.coding_events.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class HomeController {

    private final UserService userService;

    @GetMapping("/")
    public String home(Model model, Authentication auth) {
        if(auth != null) {
            UserDto userDto = userService.getLoginUser();
            model.addAttribute("user", userDto);
        }
        model.addAttribute("title", "Home");
        return "index";
    }

    @GetMapping("/login")
    public String login(Model model){
        model.addAttribute("title", "Login");
        return "login";
    }

    @GetMapping("/login-error")
    public String loginError(Model model){
        model.addAttribute("title", "Login");
        model.addAttribute("loginError", true);
        return "login";
    }

    @GetMapping("/register")
    public String register(@RequestParam(value="registrationSuccess", required=false) String success, Model model){
        model.addAttribute("title", "Register");
        model.addAttribute("registrationSuccess", success);
        model.addAttribute("user", new RegistrationRequest());

        return "register";
    }

    @PostMapping("/createUser")
    public String createUser(@Valid @ModelAttribute("user") RegistrationRequest registrationRequest, BindingResult errors,
                             Model model, RedirectAttributes redirectAttributes){
        if (userService.checkUsername(registrationRequest.getUsername())) {
            errors.rejectValue("username", "duplicate", "Username is already taken");
        }
        if (userService.checkEmail(registrationRequest.getEmailAddress())) {
            errors.rejectValue("emailAddress", "duplicate", "Email is already registered");
        }
        if (errors.hasErrors()) {
            model.addAttribute("title", "Register");
            return "register";
        }

        userService.registerUser(registrationRequest);
        redirectAttributes.addAttribute("registrationSuccess", "Success");

        return "redirect:/register";
    }

}
