package com.myproject.AgritradeHub.Controller;

import java.util.List;
import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.myproject.AgritradeHub.SendAutoEmail;
import com.myproject.AgritradeHub.Model.AllUsers;
import com.myproject.AgritradeHub.Model.AllUsers.UserRole;
import com.myproject.AgritradeHub.Model.AllUsers.UserStatus;
import com.myproject.AgritradeHub.Model.Category;
import com.myproject.AgritradeHub.Model.Enquiry;
import com.myproject.AgritradeHub.Model.Orders.OrderStatus;
import com.myproject.AgritradeHub.Model.Payment;
import com.myproject.AgritradeHub.Repository.AllUsersRepository;
import com.myproject.AgritradeHub.Repository.CategoryRepository;
import com.myproject.AgritradeHub.Repository.EnquiryRepository;
import com.myproject.AgritradeHub.Repository.OrdersRepository;
import com.myproject.AgritradeHub.Repository.PaymentRepository;
import com.myproject.AgritradeHub.Repository.ProductRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/Admin")
public class AdminController {

    @Autowired
    private HttpSession session;

    @Autowired
    private AllUsersRepository usersRepo;
    
    @Autowired
    private ProductRepository productsRepo;
    @Autowired
    private CategoryRepository categoryRepo;
    
    @Autowired
    private OrdersRepository ordersRepo;

    @Autowired
    private SendAutoEmail sendAutoEmail;
    
    @Autowired
    private EnquiryRepository enquiryRepo;
    
    @Autowired
    private PaymentRepository paymentRepo;
    @GetMapping("/Dashboard")
    public String showDashboard(Model model) {
        if (session.getAttribute("loggedInAdmin") == null) {
            return "redirect:/Login";
        }
        // ✅ Counts
        model.addAttribute("farmerCount", usersRepo.countByRole(UserRole.FARMER));
        model.addAttribute("merchantCount", usersRepo.countByRole(UserRole.MERCHANT));
        model.addAttribute("productCount", productsRepo.count());
        model.addAttribute("orderCount", ordersRepo.count());
        model.addAttribute("categoryCount", categoryRepo.count());
        model.addAttribute("enquiryCount", enquiryRepo.count());

        // ✅ Recent Enquiries (last 5)
        List<Enquiry> recentEnquiries = enquiryRepo.findTop5ByOrderByEnquiryDateDesc();
        model.addAttribute("recentEnquiries", recentEnquiries);

        // Orders by status
        long cancelledOrders = ordersRepo.countByOrderStatus(OrderStatus.CANCELLED);
        long confirmedOrders = ordersRepo.countByOrderStatus(OrderStatus.CONFIRMED);
        long deliveredOrders = ordersRepo.countByOrderStatus(OrderStatus.DELIVERED);

        model.addAttribute("cancelledOrders", cancelledOrders);
        model.addAttribute("confirmedOrders", confirmedOrders);
        model.addAttribute("deliveredOrders", deliveredOrders);

        return "Admin/Dashboard";
    }

    
    @GetMapping("/ManageFarmers")
    public String showManageFarmers(Model model) {
        if (session.getAttribute("loggedInAdmin") == null) {
            return "redirect:/Login";
        }
        List<AllUsers> farmerList = usersRepo.findAllByRole(UserRole.FARMER);
        model.addAttribute("farmerList", farmerList);
        return "Admin/ManageFarmers";
    }

    @GetMapping("/FarmerStatus")
    public String updateFarmerStatus(@RequestParam long id, RedirectAttributes attributes) {
        if (session.getAttribute("loggedInAdmin") == null) {
            return "redirect:/Login";
        }
        try {
            AllUsers farmer = usersRepo.findById(id).orElseThrow(() -> new Exception("Farmer not found"));
            if (farmer.getStatus().equals(UserStatus.PENDING)) {
                farmer.setStatus(UserStatus.VERIFIED);
            } else if (farmer.getStatus().equals(UserStatus.VERIFIED)) {
                farmer.setStatus(UserStatus.DISABLED);
            } else {
                farmer.setStatus(UserStatus.VERIFIED);
            }
            usersRepo.save(farmer);
            sendAutoEmail.sendApprovalEmail(farmer);  
            attributes.addFlashAttribute("msg", farmer.getName() + " Status Successfully Updated");
        } catch (Exception e) {
            attributes.addFlashAttribute("msg", "Error: " + e.getMessage());
        }
        return "redirect:/Admin/ManageFarmers";
    }


    
    @GetMapping("/ManageMerchant")
    public String showManageMerchants(Model model) {
        if (session.getAttribute("loggedInAdmin") == null) {
            return "redirect:/loginhere";
        }
        List<AllUsers> merchantList = usersRepo.findAllByRole(UserRole.MERCHANT);
        model.addAttribute("merchantList", merchantList);
        return "Admin/ManageMerchant";
    }

    @GetMapping("/MerchantStatus")
    public String updateMerchantStatus(@RequestParam long id, RedirectAttributes attributes) {
        if (session.getAttribute("loggedInAdmin") == null) {
            return "redirect:/Loginhere";
        }
        try {
            AllUsers merchant = usersRepo.findById(id).orElseThrow(() -> new Exception("Merchant not found"));
            if (merchant.getStatus().equals(UserStatus.PENDING)) {
                merchant.setStatus(UserStatus.VERIFIED);
            } else if (merchant.getStatus().equals(UserStatus.VERIFIED)) {
                merchant.setStatus(UserStatus.DISABLED);
            } else {
                merchant.setStatus(UserStatus.VERIFIED);
            }
            usersRepo.save(merchant);
            attributes.addFlashAttribute("msg", merchant.getName() + " Status Successfully Updated");
        } catch (Exception e) {
            attributes.addFlashAttribute("msg", "Error: " + e.getMessage());
        }
        return "redirect:/Admin/ManageMerchant";
    }

   
    @GetMapping("/enquiry")
    public String showEnquiries(Model model) {
        if (session.getAttribute("loggedInAdmin") == null) {
            return "redirect:/loginhere";
        }
        List<Enquiry> enquiryList = enquiryRepo.findAll();
        model.addAttribute("enquiryList", enquiryList);
        return "Admin/enquiry";
    }

  
    @GetMapping("/EnquiryStatus")
    public String updateEnquiryStatus(@RequestParam long id, RedirectAttributes attributes) {
        if (session.getAttribute("loggedInAdmin") == null) {
            return "redirect:/Login";
        }
        try {
            Enquiry enquiry = enquiryRepo.findById(id).orElseThrow(() -> new Exception("Enquiry not found"));
            if ("PENDING".equals(enquiry.getStatus())) {
                enquiry.setStatus("RESPONDED");
            } else {
                enquiry.setStatus("PENDING");
            }
            enquiryRepo.save(enquiry);
            attributes.addFlashAttribute("msg", "Enquiry Status Successfully Updated");
        } catch (Exception e) {
            attributes.addFlashAttribute("msg", "Error: " + e.getMessage());
        }
        return "redirect:/Admin/Enquiry";
    }

   
    @GetMapping("/AddEnquiry")
    public String showAddEnquiryForm(Model model) {
        if (session.getAttribute("loggedInAdmin") == null) {
            return "redirect:/Login";
        }
        model.addAttribute("enquiry", new Enquiry());
        return "Admin/AddEnquiry";
    }

   
    @PostMapping("/AddEnquiry")
    public String saveEnquiry(@ModelAttribute("enquiry") Enquiry enquiry, RedirectAttributes attributes) {
        if (session.getAttribute("loggedInAdmin") == null) {
            return "redirect:/Login";
        }
        try {
            enquiry.setEnquiryDate(LocalDateTime.now());
            enquiry.setStatus("PENDING");
            enquiryRepo.save(enquiry);
            attributes.addFlashAttribute("msg", "Enquiry submitted successfully");
            return "redirect:/Admin/Enquiry";
        } catch (Exception e) {
            attributes.addFlashAttribute("msg", "Failed to submit enquiry: " + e.getMessage());
            return "redirect:/Admin/AddEnquiry";
        }
    }

    
    @GetMapping("/AddCategory")
    public String showAddCategory(Model model) {
        if (session.getAttribute("loggedInAdmin") == null) {
            return "redirect:/Login";
        }
        List<Category> categories = categoryRepo.findAll();
        model.addAttribute("categories", categories);
        model.addAttribute("category", new Category());
        return "Admin/AddCategory";
    }

    // Category Management - Add Category
    @PostMapping("/AddCategory")
    public String addCategory(@ModelAttribute Category category, RedirectAttributes attributes) {
        if (session.getAttribute("loggedInAdmin") == null) {
            return "redirect:/Login";
        }
        try {
            categoryRepo.save(category);
            attributes.addFlashAttribute("msg", "Category Successfully Added");
            return "redirect:/Admin/AddCategory";
        } catch (Exception e) {
            attributes.addFlashAttribute("msg", "Failed to add category: " + e.getMessage());
            return "redirect:/Admin/AddCategory";
        }
    }

    
    @GetMapping("/DeleteCategory")
    public String deleteCategory(@RequestParam long id, RedirectAttributes attributes) {
        if (session.getAttribute("loggedInAdmin") == null) {
            return "redirect:/Login";
        }
        try {
            categoryRepo.deleteById(id);
            attributes.addFlashAttribute("msg", "Category Successfully Deleted");
        } catch (Exception e) {
            attributes.addFlashAttribute("msg", "Failed to delete category: " + e.getMessage());
        }
        return "redirect:/Admin/AddCategory";
    }
    @GetMapping("/ManageOrders")
    public String manageOrders(Model model) {
        List<Payment> payments = paymentRepo.findAll();
        model.addAttribute("paymentList", payments);
        model.addAttribute("content", "Admin/ManageOrders :: layout"); // or whatever your correct fragment is

        return "Admin/Adminbase";
    }

    @GetMapping("/ViewOrder")
    public String ShowViewOrder(Model model, HttpSession session) {
        if (session.getAttribute("loggedInAdmin") == null) {
            return "redirect:/loginhere";
        }

        List<Payment> payList = paymentRepo.findAll();
        model.addAttribute("payList", payList);
        return "Admin/ViewOrder";  
    }


    
    @GetMapping("/logout")
    public String logout() {
        session.removeAttribute("loggedInAdmin");
        return "redirect:/loginhere";
    }
    @GetMapping("/ChangePassword")
	public String showChangePassword() {
		
		if (session.getAttribute("loggedInAdmin")==null){
			return "redirect:/loginhere";
		}
		
		return "Admin/ChangePassword";
	
    }
    @PostMapping("/ChangePassword")
    public String ChangePassword(HttpServletRequest request, RedirectAttributes attributes) {
        try {
            String oldPassword = request.getParameter("oldPassword");
            String newPassword = request.getParameter("newPassword");
            String confirmPassword = request.getParameter("confirmPassword");

            if (!newPassword.equals(confirmPassword)) {
                attributes.addFlashAttribute("msg", "New password and confirm password do not match.");
                return "redirect:/Admin/ChangePassword";
            }

            AllUsers Admin = (AllUsers) session.getAttribute("loggedInAdmin");
            if (Admin == null) {
                // Session expired or user not logged in
                return "redirect:/loginhere";
            }

            if (oldPassword.equals(newPassword)) {
                attributes.addFlashAttribute("msg", "New password cannot be the same as old password.");
                return "redirect:/Admin/ChangePassword";
            }

            if (!oldPassword.equals(Admin.getPassword())) {
                attributes.addFlashAttribute("msg", "Invalid old password.");
                return "redirect:/Admin/ChangePassword";
            }

            // All validations passed - update password
            Admin.setPassword(newPassword);
            usersRepo.save(Admin);
            session.removeAttribute("loggedInAdmin");

            attributes.addFlashAttribute("msg", "Password changed successfully. Please login again.");
            return "redirect:/loginhere";

        } catch (Exception e) {
            attributes.addFlashAttribute("msg", "Error occurred while changing password: " + e.getMessage());
            return "redirect:/Admin/ChangePassword";
        }
    }

    
    
    
    
    
    
    
    
    
    
    
    
    
    
}
