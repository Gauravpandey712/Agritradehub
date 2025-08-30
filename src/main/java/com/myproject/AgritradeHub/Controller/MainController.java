package com.myproject.AgritradeHub.Controller;

import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.myproject.AgritradeHub.Model.AllUsers;
import com.myproject.AgritradeHub.Model.AllUsers.UserRole;
import com.myproject.AgritradeHub.Model.AllUsers.UserStatus;
import com.myproject.AgritradeHub.Model.Enquiry;
import com.myproject.AgritradeHub.Repository.AllUsersRepository;


import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Controller
public class MainController {
    @Autowired
    private AllUsersRepository userRepo;

    // Index page
    @GetMapping("/")
    public String ShowIndex() {
        return "index";
    }

    // About Us page
    @GetMapping("/AboutUs")
    public String ShowAboutUs() {
        return "aboutus";
    }

    // Services page
    @GetMapping("/Services")
    public String ShowServices() {
        return "services";
    }

    // Farmer Registration - GET
    @GetMapping("/FarmerRegistration")
    public String ShowFarmerRegistration(Model model) {
        AllUsers farmer = new AllUsers();
        model.addAttribute("farmer", farmer);
        return "FarmerRegistration";
    }

    // Farmer Registration - POST
    @PostMapping("/FarmerRegistration")
    public String FarmerRegistration(@ModelAttribute AllUsers farmer, RedirectAttributes attributes) {
        try {
            if (userRepo.existsByEmail(farmer.getEmail())) {
                attributes.addFlashAttribute("msg", "User already exists");
                return "redirect:/FarmerRegistration";
            }
            farmer.setRegDate(LocalDateTime.now());
            farmer.setRole(UserRole.FARMER);
            farmer.setStatus(UserStatus.PENDING);
            userRepo.save(farmer);
            attributes.addFlashAttribute("msg", "Farmer Registration Successful");
            return "redirect:/FarmerRegistration";
        } catch (Exception e) {
            attributes.addFlashAttribute("msg", "An error occurred during registration");
            return "redirect:/FarmerRegistration";
        }
    }

    // Merchant Registration - GET
    @GetMapping("/MerchantRegistration")
    public String ShowMerchantRegistration(Model model) {
        AllUsers merchant = new AllUsers();
        model.addAttribute("merchant", merchant);
        return "MerchantRegistration";
    }

    // Merchant Registration - POST
    @PostMapping("/MerchantRegistration")
    public String MerchantRegistration(@ModelAttribute AllUsers merchant, RedirectAttributes attributes) {
        try {
            if (userRepo.existsByEmail(merchant.getEmail())) {
                attributes.addFlashAttribute("msg", "User already exists");
                return "redirect:/MerchantRegistration";
            }
            merchant.setRegDate(LocalDateTime.now());
            merchant.setRole(UserRole.MERCHANT);
            merchant.setStatus(UserStatus.PENDING);
            userRepo.save(merchant);
            attributes.addFlashAttribute("msg", "Merchant Registration Successful");
            return "redirect:/MerchantRegistration";
        } catch (Exception e) {
            attributes.addFlashAttribute("msg", "An error occurred during registration");
            return "redirect:/MerchantRegistration";
        }
    }
    @GetMapping("/ContactUs")
    public String ShowContactForm(Model model) {
    	
        model.addAttribute("enquiry", new Enquiry());
        return "ContactUs";
    }



    // Login page - GET
    @GetMapping("/loginhere")
    public String Showloginhere() {
        return "loginhere";
    }

    // Login - POST
    @PostMapping("/loginhere")
    public String Login(HttpServletRequest request, RedirectAttributes attributes, HttpSession session) {
        try {
            String email = request.getParameter("email");
            String password = request.getParameter("password");

            if (!userRepo.existsByEmail(email)) {
                attributes.addFlashAttribute("msg", "User not Found!!");
                return "redirect:/loginhere";
            }

            AllUsers user = userRepo.findByEmail(email);

            if (password.equals(user.getPassword())) {
                if (user.getStatus().equals(UserStatus.VERIFIED)) {
                    // Verified user, direct based on role
                    if (user.getRole().equals(UserRole.ADMIN)) {
                        session.setAttribute("loggedInAdmin", user);
                        return "redirect:/Admin/Dashboard";
                    } else if (user.getRole().equals(UserRole.FARMER)) {
                        session.setAttribute("loggedInFarmer", user);
                        return "redirect:/Farmer/Dashboard";
                    } else if (user.getRole().equals(UserRole.MERCHANT)) {
                        session.setAttribute("loggedInMerchant", user);
                        return "redirect:/Merchant/Dashboard";
                    }
                } else if (user.getStatus().equals(UserStatus.PENDING)) {
                    attributes.addFlashAttribute("msg", "Registration pending, please wait for admin approval");
                } else {
                    attributes.addFlashAttribute("msg", "Login disabled, please contact administration");
                }
            } else {
                attributes.addFlashAttribute("msg", "Invalid password");
            }
            return "redirect:/loginhere";
        } catch (Exception e) {
            attributes.addFlashAttribute("msg", "An error occurred during login");
            return "redirect:/loginhere";
        }
    }
}
