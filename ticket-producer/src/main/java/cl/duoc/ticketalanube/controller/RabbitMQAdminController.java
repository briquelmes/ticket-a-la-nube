package cl.duoc.ticketalanube.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.duoc.ticketalanube.dto.BindingDTO;
import cl.duoc.ticketalanube.service.AdminRabbitService;

@RestController
@RequestMapping("/rabbit-admin")
public class RabbitMQAdminController {

	private final AdminRabbitService adminRabbitService;

	public RabbitMQAdminController(AdminRabbitService adminRabbitService) {
		this.adminRabbitService = adminRabbitService;
	}

	@PostMapping("/colas/{nombreCola}")
	public ResponseEntity<Void> crearCola(@PathVariable String nombreCola) {
		adminRabbitService.crearCola(nombreCola);
		return ResponseEntity.ok().build();
	}

	@PostMapping("/exchanges/{nombreExchange}")
	public ResponseEntity<Void> crearExchange(@PathVariable String nombreExchange) {
		adminRabbitService.crearExchange(nombreExchange);
		return ResponseEntity.ok().build();
	}

	@PostMapping("/bindings")
	public ResponseEntity<Void> crearBinding(@RequestBody BindingDTO binding) {
		adminRabbitService.crearBinding(binding);
		return ResponseEntity.ok().build();
	}

	@DeleteMapping("/colas/{nombreCola}")
	public ResponseEntity<Void> eliminarCola(@PathVariable String nombreCola) {
		adminRabbitService.eliminarCola(nombreCola);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/exchanges/{nombreExchange}")
	public ResponseEntity<Void> eliminarExchange(@PathVariable String nombreExchange) {
		adminRabbitService.eliminarExchange(nombreExchange);
		return ResponseEntity.noContent().build();
	}
}
