package com.myproject.AgritradeHub.Controller;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.myproject.AgritradeHub.SendAutoEmail;
import com.myproject.AgritradeHub.API.PaymentService;
import com.myproject.AgritradeHub.Model.AllUsers;
import com.myproject.AgritradeHub.Model.Category;
import com.myproject.AgritradeHub.Model.Orders;
import com.myproject.AgritradeHub.Model.Orders.OrderStatus;
import com.myproject.AgritradeHub.Model.Payment;
import com.myproject.AgritradeHub.Model.Products;
import com.myproject.AgritradeHub.Model.Products.ProductStatus;
import com.myproject.AgritradeHub.Repository.AllUsersRepository;
import com.myproject.AgritradeHub.Repository.CategoryRepository;
import com.myproject.AgritradeHub.Repository.OrdersRepository;
import com.myproject.AgritradeHub.Repository.PaymentRepository;
import com.myproject.AgritradeHub.Repository.ProductRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/Merchant")
public class MerchantController {

    @Autowired
    private HttpSession session;
    
    @Autowired
    private PaymentService paymentService;
    
    @Autowired
    private AllUsersRepository usersRepo;

    @Autowired
    private CategoryRepository categoryRepo;

    @Autowired
    private ProductRepository productRepo;
    
    @Autowired
    private SendAutoEmail sendAutoEmail;
    
    
    
    
    @Autowired
    private OrdersRepository orderRepo;
    
    @Autowired
    private PaymentRepository paymentRepo;
    @GetMapping("/Dashboard")
    public String showDashboard(Model model, @RequestParam(value = "category", required = false) String categoryName) {

        if (session.getAttribute("loggedInMerchant") == null) {
            return "redirect:/loginhere";
        }

        List<Category> categories = categoryRepo.findAll();
        model.addAttribute("categories", categories);
        model.addAttribute("selectedCategory", categoryName);

        List<Products> productList;
        if (categoryName != null && !categoryName.isEmpty()) {
            productList = productRepo.findAllByCategory(categoryName);
        } else {
            productList = productRepo.findAll();
        }
        
        // Ensure productList is never null to avoid Thymeleaf errors
        if (productList == null) {
            productList = new ArrayList<>();
        }

        // Use the key 'productList' consistently as in template
        model.addAttribute("productList", productList);

        return "Merchant/Dashboard";
    }
    @GetMapping("/BuyProduct")
	public String ShowBuyProduct(@RequestParam("id") long id, Model model, RedirectAttributes attributes) {
		if (session.getAttribute("loggedInMerchant") == null) {
			attributes.addFlashAttribute("error", "Session Expired ⚠️");
			return "redirect:/MerchantLogin";
		}

		Products product = productRepo.findById(id).orElseThrow();
		model.addAttribute("razorpayKeyId", "rzp_live_Io1s9ctQtD0G1b");

		model.addAttribute("product", product);
		return "Merchant/BuyProduct";
	}

	@GetMapping("/create-order")
	@ResponseBody
	public Map<String, Object> createRazorpayOrder(@RequestParam long productId, @RequestParam int quantity) {
		Map<String, Object> data = new HashMap<>();
		try {
			Products product = productRepo.findById(productId).orElseThrow();
			int amount = product.getPricePerUnit().multiply(BigDecimal.valueOf(quantity)).intValue();
			//int amount = (int) (product.getPricePerUnit()*quantity);
			com.razorpay.Order razorOrder = paymentService.createRazorpayOrder(amount);

			data.put("orderId", razorOrder.get("id"));
			data.put("razorpayKeyId", "rzp_live_Io1s9ctQtD0G1b");
			data.put("amount", amount * 100); // paise
			data.put("currency", "INR");
		} catch (Exception e) {
			data.put("error", e.getMessage());
		}
		return data;
	}

	@PostMapping("/verify_payment")
	public String verifyPayment(@RequestParam("paymentId") String paymentId,
								@RequestParam("orderId") String razorpayOrderId, 
								@RequestParam("signature") String signature,
								@RequestParam("productId") long productId, 
								@RequestParam("buyQuantity") int quantity, 
								Model model, RedirectAttributes attributes) {
		try {
			AllUsers merchant = (AllUsers) session.getAttribute("loggedInMerchant");
			Products product = productRepo.findById(productId).orElseThrow();

			// Save Order
			Orders order = new Orders();
			order.setProductName(product.getProductName());
			order.setPricePerUnit(product.getPricePerUnit());
			order.setQuantity(quantity);
			order.setFarmer(product.getFarmer());
			order.setMerchant(merchant);
			order.setOrderStatus(OrderStatus.CONFIRMED);
			order.setOrderDate(LocalDateTime.now());
			orderRepo.save(order);

			// Save Payment
			Payment payment = new Payment();
			payment.setOrder(order);

			long transactionId = System.currentTimeMillis();

			payment.setTransactionId(transactionId);
			payment.setPayId(paymentId);
			payment.setAmount(product.getPricePerUnit().multiply(BigDecimal.valueOf(quantity)));
			payment.setPaymentMode("Online");
			payment.setPaymentDate(LocalDateTime.now());

			paymentRepo.save(payment);

			// Update Quantity
			if (product != null) {
				int remainingQty = product.getQuantity()- order.getQuantity();
				if (remainingQty <= 0) {
					remainingQty = 0;
					product.setStatus(ProductStatus.OUT_OF_STOCK);
				}
				product.setQuantity(remainingQty);

				productRepo.save(product);
			}

			sendAutoEmail.sendOrderConfirmationEmail(order);

			attributes.addFlashAttribute("msg", true);
			attributes.addFlashAttribute("transactionId", transactionId);
			attributes.addFlashAttribute("quantity", quantity);

			return "redirect:/Merchant/BuyProduct?id=" + productId;
		} catch (Exception e) {
			attributes.addFlashAttribute("error", "Payment verification failed: " + e.getMessage());
			return "redirect:/Merchant/BuyProduct?id=" + productId;
		}
	}
	@GetMapping("/MyOrders")
	public String ShowMyOrders(Model model) {
		
		if( session.getAttribute("loggedInMerchant")==null) {
			return "redirect:/loginhere";
			
		}
		AllUsers merchant =(AllUsers) session.getAttribute("loggedInMerchant");
		List<Orders> orderList = orderRepo.findAllByMerchant(merchant);
		model.addAttribute("orderList", orderList);
		return "Merchant/MyOrders";
	}
	@GetMapping("/CancelOrder")
	public String CancelOrder(@RequestParam("id") long id,RedirectAttributes attributes)
	{
	try {
		Orders order =orderRepo.findById(id).get();
		Payment payment = paymentRepo.findByOrder(order);
		
		PaymentService refundService = new PaymentService();
		refundService.refundPayment( payment.getPayId());
		order.setOrderStatus(OrderStatus.CANCELLED);
		orderRepo.save(order);
		sendAutoEmail.sendOrderConfirmationEmail(order);
		attributes.addFlashAttribute("msg", "Order successfully Cancelled");
		
		
		
		return "redirect:/Merchant/MyOrders";
	} catch (Exception e) {
		attributes.addFlashAttribute("msg", e.getMessage());
		return "redirect:/Merchant/MyOrders";
	}	
		
	}
	
    @GetMapping("/ChangePassword")
    public String showChangePassword() {
        if (session.getAttribute("loggedInMerchant") == null) {
            return "redirect:/loginhere";
        }
        return "Merchant/ChangePassword";
    }
    @PostMapping("/ChangePassword")
    public String ChangePassword(HttpServletRequest request, RedirectAttributes attributes) {
        try {
            String oldPassword = request.getParameter("oldPassword");
            String newPassword = request.getParameter("newPassword");
            String confirmPassword = request.getParameter("confirmPassword");

            if (!newPassword.equals(confirmPassword)) {
                attributes.addFlashAttribute("msg", "New password and confirm password do not match.");
                return "redirect:/Merchant/ChangePassword";
            }

            AllUsers merchant = (AllUsers) session.getAttribute("loggedInMerchant");
            if (merchant == null) {
                // Session expired or user not logged in
                return "redirect:/loginhere";
            }

            if (oldPassword.equals(newPassword)) {
                attributes.addFlashAttribute("msg", "New password cannot be the same as old password.");
                return "redirect:/Merchant/ChangePassword";
            }

            if (!oldPassword.equals(merchant.getPassword())) {
                attributes.addFlashAttribute("msg", "Invalid old password.");
                return "redirect:/Merchant/ChangePassword";
            }

            // All validations passed - update password
            merchant.setPassword(newPassword);
            usersRepo.save(merchant);
            session.removeAttribute("loggedInMerchant");

            attributes.addFlashAttribute("msg", "Password changed successfully. Please login again.");
            return "redirect:/loginhere";

        } catch (Exception e) {
            attributes.addFlashAttribute("msg", "Error occurred while changing password: " + e.getMessage());
            return "redirect:/Merchant/ChangePassword";
        }
    }

    
    @GetMapping("/Logout")
    public String logout() {
        session.removeAttribute("loggedInMerchant");
        return "redirect:/loginhere";
    }
}
