package com.myproject.AgritradeHub.Controller;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.myproject.AgritradeHub.Model.Category;
import com.myproject.AgritradeHub.Model.Orders;
import com.myproject.AgritradeHub.Model.Orders.OrderStatus;
import com.myproject.AgritradeHub.Model.Products;
import com.myproject.AgritradeHub.Model.Products.ProductStatus;
import com.myproject.AgritradeHub.API.PaymentService;
import com.myproject.AgritradeHub.Model.AllUsers;
import com.myproject.AgritradeHub.Repository.AllUsersRepository;
import com.myproject.AgritradeHub.Repository.CategoryRepository;
import com.myproject.AgritradeHub.Repository.OrdersRepository;
import com.myproject.AgritradeHub.Repository.PaymentRepository;
import com.myproject.AgritradeHub.Repository.ProductRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/Farmer")
public class FarmerController {

    @Autowired
    private HttpSession session;
    @Autowired
    private CategoryRepository categoryRepo;
    
    @Autowired
    private ProductRepository productRepo;
    
    @Autowired
    private PaymentRepository paymentRepo;
    
    @Autowired
    private OrdersRepository OrdersRepo;
    
    @Autowired
    private AllUsersRepository userRepo;
    
    @GetMapping("/Dashboard")
    public String showDashboard(Model model) {
        if (session.getAttribute("loggedInFarmer") == null) {
            return "redirect:/loginhere";
        }
        
        AllUsers farmer = (AllUsers) session.getAttribute("loggedInFarmer");
        model.addAttribute("totalProducts", productRepo.countByFarmer(farmer));
        model.addAttribute("totalOrders", OrdersRepo.countByFarmer(farmer));
        model.addAttribute("completedOrders", countByfarmerAndordersStatus(farmer, OrderStatus.DELIVERED));
        model.addAttribute("cancelledOrders", countByfarmerAndordersStatus(farmer, OrderStatus.CANCELLED));
        
        List<Orders> recentOrders = OrdersRepo.findTop5ByFarmerOrderByOrderDateDesc(farmer);
        model.addAttribute("recentOrders", recentOrders);
        model.addAttribute("totalRevenue", OrdersRepo.getTotalRevenueByFarmerId(farmer.getId()));
        model.addAttribute("monthlyRevenue", OrdersRepo.getCurrentMonthRevenue(farmer.getId()));
        model.addAttribute("topProduct", OrdersRepo.getMostOrderedProduct(farmer.getId()));
        
        BigDecimal inStockRevenue = productRepo.calculateInStockRevenue(farmer.getId());
        model.addAttribute("inStockRevenue", inStockRevenue != null ? inStockRevenue : BigDecimal.ZERO);
        
        return "Farmer/Dashboard";
    }

    private Object countByfarmerAndordersStatus(AllUsers farmer, OrderStatus delivered) {
		// TODO Auto-generated method stub
		return null;
	}

	@GetMapping("/AddProduct")
    public String showAddProduct(Model model) {
        if (session.getAttribute("loggedInFarmer") == null) {
            return "redirect:/loginhere";
        }
        List<Category> categories = categoryRepo.findAll();
        model.addAttribute("categories", categories);
        model.addAttribute("product", new Products());
        return "Farmer/AddProduct";
    }

    @PostMapping("/AddProduct")
    public String addProduct(@ModelAttribute("product") Products product,
                             @RequestParam("ImageFile") MultipartFile productImage,
                             RedirectAttributes attributes) {
        if (session.getAttribute("loggedInFarmer") == null) {
            return "redirect:/loginhere";
        }
        try {
            String storageFileName = UUID.randomUUID() + "_" + productImage.getOriginalFilename();
            String uploadDir = "Public/ProductImage/";
            Path uploadPath = Paths.get(uploadDir);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }
            try (InputStream inputStream = productImage.getInputStream()) {
                Files.copy(inputStream, Paths.get(uploadDir + storageFileName), StandardCopyOption.REPLACE_EXISTING);
            }
            product.setProductImage(storageFileName);
            if (product.getQuantity() <= 0) {
                attributes.addFlashAttribute("msg", "Please enter product quantity");
                return "redirect:/Farmer/AddProduct";
            }
            product.setStatus(ProductStatus.AVAILABLE);

            AllUsers farmer = (AllUsers) session.getAttribute("loggedInFarmer");
            product.setFarmer(farmer);

            productRepo.save(product);

            attributes.addFlashAttribute("msg", "Product added successfully");
            return "redirect:/Farmer/AddProduct";
        } catch (Exception e) {
            attributes.addFlashAttribute("msg", "Error: " + e.getMessage());
            return "redirect:/Farmer/AddProduct";
        }
    }

    @GetMapping("/ManageProduct")
    public String showManageProduct(Model model) {
        if (session.getAttribute("loggedInFarmer") == null) {
            return "redirect:/loginhere";
        }
        AllUsers farmer = (AllUsers) session.getAttribute("loggedInFarmer");
        List<Products> productsList = productRepo.findAllByFarmer(farmer);
        model.addAttribute("productList", productsList);
        return "Farmer/ManageProduct";
    }
    @GetMapping("/UpdateProduct")
    public String ShowUpdateProduct(@RequestParam("id") long id,Model model) {
    	if (session.getAttribute("loggedInFarmer") == null) {
            return "redirect:/loginhere";
        }
    	Products products = productRepo.findById(id).get();
    	model.addAttribute("product", products);
    	return "Farmer/UpdateProduct";
    }
    @PostMapping("/UpdateProduct")
    public String updateProduct(@ModelAttribute("product") Products product, @RequestParam("productId") long productId, RedirectAttributes attributes) {
        try {
            Products existingProduct = productRepo.findById(productId)
                .orElseThrow(() -> new Exception("Product not found"));
            existingProduct.setQuantity(product.getQuantity());
            existingProduct.setProductName(product.getProductName());
            existingProduct.setPricePerUnit(product.getPricePerUnit()); // Add this line if your form supports price update
            existingProduct.setStatus(ProductStatus.AVAILABLE);
            productRepo.save(existingProduct);
            attributes.addFlashAttribute("msg", "Product updated successfully");
            return "redirect:/Farmer/UpdateProduct?id=" + productId;
        } catch (Exception e) {
            attributes.addFlashAttribute("msg", e.getMessage());
            return "redirect:/Farmer/UpdateProduct?id=" + productId;
        }
    }

    @GetMapping("/ManageOrders")
    public String ShowManageOrders(Model model) 
    {
    	 if(session.getAttribute("loggedInFarmer")==null) {
    		 
    		 return "redirect:/loginhere"; 
    	 }
    	 AllUsers farmer=(AllUsers) session.getAttribute("loggedInFarmer");
    	 List<Orders> orderList = OrdersRepo.findAllByFarmer(farmer);
    	 model.addAttribute("orderList", orderList);
    	  return "Farmer/ManageOrders";
    }
    
    public String CancelOrder(@RequestParam long id)
    {
    	try {
    		Orders order = OrdersRepo.findById(id).get();
    		com.myproject.AgritradeHub.Model.Payment payment =paymentRepo.findByOrder(order);
    		PaymentService refundService=new PaymentService();
    		refundService.refundPayment(payment.getPayId());
    		order.setOrderStatus(OrderStatus.CANCELLED);
    		OrdersRepo.save(order);
    		
    		return "redirect:Farmer/ManageOrders";
		} catch (Exception e) {
			return "redirect:Farmer/ManageOrders";
		}
    }
    @GetMapping("/UpdateOrderStatus")
    public String UpdateOrderStatus(@RequestParam("id") long id,RedirectAttributes attributes) {
    	try {
    		Orders order = OrdersRepo.findById(id).get();
    		if(order.getOrderStatus().equals(OrderStatus.CONFIRMED)) {
    			order.setOrderStatus(OrderStatus.DISPATCHED);
    			
    			
    		}else if (order.getOrderStatus().equals(OrderStatus.DISPATCHED)) {
    			order.setOrderStatus(OrderStatus.DELIVERED); 
				
			}
    		return "redirect:Farmer/ManageOrders";
		} catch (Exception e) {
		
			
			return "redirect:Farmer/ManageOrders";
		}
    }
    @GetMapping("/UserProfile")
    private String ShowUserProfile(Model model) {
    	
    	if(session.getAttribute("loggedInFarmer")==null) {
    	 AllUsers farmer=(AllUsers) session.getAttribute("loggedInFarmer");
    	 model.addAttribute("farmer", farmer); 
   		 return "redirect:/loginhere"; 
   		 }
    	return "Farmer/UserProfile";
    }
    
    @PostMapping("/UserProfile")
    public String updateUserProfile(@RequestParam("ImageFile") MultipartFile profilePic, RedirectAttributes attributes) {
        try {
            // Generate a unique storage filename using current time and original filename
            String storageFileName = System.currentTimeMillis() + "_" + profilePic.getOriginalFilename();

            // Define the directory where profile pictures will be stored (adjust path as needed)
            String uploadDir = "public/profilepictures";

            // Use java.nio.file.Path for the upload directory
            Path uploadPath = Path.of(uploadDir);

            // Create directories if they do not exist
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            // Copy the uploaded file to the target location, replacing existing file if any
            try (InputStream inputStream = profilePic.getInputStream()) {
                Path filePath = uploadPath.resolve(storageFileName);
                Files.copy(inputStream, filePath, StandardCopyOption.REPLACE_EXISTING);
            }

            // Get the logged-in user from session (adjust attribute name accordingly)
            AllUsers user = (AllUsers) session.getAttribute("loggedInfarmer");
            if (user == null) {
                attributes.addFlashAttribute("msg", "User session expired. Please login again.");
                return "redirect:/farmer/Login";
            }

            // Update user profile picture filename in database
            user.setProfilePic(storageFileName);
            userRepo.save(user);

            // Add success message and redirect
            attributes.addFlashAttribute("msg", "Profile picture updated successfully");
            return "redirect:/farmer/UserProfile";

        } catch (Exception e) {
            e.printStackTrace();
            attributes.addFlashAttribute("msg", "Failed to update profile picture: " + e.getMessage());
            return "redirect:/farmer/UserProfile";
        }
    }

    
    
    @GetMapping("/Logout")
    public String logout() {
        session.removeAttribute("loggedInFarmer");
        return "redirect:/loginhere";
}
    @GetMapping("/ChangePassword")
	public String showChangePassword() {
		
		if (session.getAttribute("loggedInFarmer")==null){
			return "redirect:/loginhere";
		}
		
		return "Farmer/ChangePassword";
	}
    @PostMapping("/ChangePassword")
    public String changeFarmerPassword(HttpServletRequest request, RedirectAttributes attributes, HttpSession session) {
        try {
            String oldPassword = request.getParameter("oldPassword");
            String newPassword = request.getParameter("newPassword");
            String confirmPassword = request.getParameter("confirmPassword");

            if (!newPassword.equals(confirmPassword)) {
                attributes.addFlashAttribute("msg", "New password and confirm password do not match.");
                return "redirect:/Farmer/ChangePassword";
            }

            AllUsers farmer = (AllUsers) session.getAttribute("loggedInFarmer");
            if (farmer == null) {
                // Session expired or user not logged in
                return "redirect:/loginhere";
            }

            if (oldPassword.equals(newPassword)) {
                attributes.addFlashAttribute("msg", "New password cannot be the same as old password.");
                return "redirect:/Farmer/ChangePassword";
            }

            if (!oldPassword.equals(farmer.getPassword())) {
                attributes.addFlashAttribute("msg", "Invalid old password.");
                return "redirect:/Farmer/ChangePassword";
            }

            // Update password
            farmer.setPassword(newPassword);
            userRepo.save(farmer);

            // Remove session attribute to force re-login
            session.removeAttribute("loggedInFarmer");

            attributes.addFlashAttribute("msg", "Password changed successfully. Please login again.");
            return "redirect:/loginhere";

        } catch (Exception e) {
            attributes.addFlashAttribute("msg", "Error occurred while changing password: " + e.getMessage());
            return "redirect:/Farmer/ChangePassword";
        }
    }
    
    
} 