package cl.duoc.ticketalanube.service;

import cl.duoc.ticketalanube.dto.BindingDTO;

public interface AdminRabbitService {

	void crearCola(String nombreCola);

	void crearExchange(String nombreExchange);

	void crearBinding(BindingDTO binding);

	void eliminarCola(String nombreCola);

	void eliminarExchange(String nombreExchange);
}
