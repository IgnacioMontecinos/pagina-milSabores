package com.ferreteria.losmaestros.service;

import com.ferreteria.losmaestros.domain.DetalleOrden;
import com.ferreteria.losmaestros.domain.EstadoOrden;
import com.ferreteria.losmaestros.domain.Orden;
import com.ferreteria.losmaestros.domain.Producto;
import com.ferreteria.losmaestros.domain.TipoEntrega;
import com.ferreteria.losmaestros.domain.Usuario;
import com.ferreteria.losmaestros.dto.CrearOrdenRequest;
import com.ferreteria.losmaestros.dto.DetalleOrdenResponse;
import com.ferreteria.losmaestros.dto.OrdenItemRequest;
import com.ferreteria.losmaestros.dto.OrdenResponse;
import com.ferreteria.losmaestros.exception.BadRequestException;
import com.ferreteria.losmaestros.exception.ForbiddenException;
import com.ferreteria.losmaestros.exception.ResourceNotFoundException;
import com.ferreteria.losmaestros.repository.OrdenRepository;
import com.ferreteria.losmaestros.repository.ProductoRepository;
import com.ferreteria.losmaestros.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class OrdenService {

    private static final DateTimeFormatter FORMATO_FECHA_NUMERO = DateTimeFormatter.BASIC_ISO_DATE;
    private static final Map<EstadoOrden, Set<EstadoOrden>> TRANSICIONES = Map.of(
            EstadoOrden.RECIBIDA, EnumSet.of(EstadoOrden.EN_PREPARACION, EstadoOrden.CANCELADA),
            EstadoOrden.EN_PREPARACION, EnumSet.of(EstadoOrden.LISTA, EstadoOrden.CANCELADA),
            EstadoOrden.LISTA, EnumSet.of(EstadoOrden.ENTREGADA, EstadoOrden.CANCELADA),
            EstadoOrden.ENTREGADA, EnumSet.noneOf(EstadoOrden.class),
            EstadoOrden.CANCELADA, EnumSet.noneOf(EstadoOrden.class)
    );

    private final OrdenRepository ordenes;
    private final ProductoRepository productos;
    private final UsuarioRepository usuarios;

    public OrdenService(OrdenRepository ordenes, ProductoRepository productos, UsuarioRepository usuarios) {
        this.ordenes = ordenes;
        this.productos = productos;
        this.usuarios = usuarios;
    }

    public OrdenResponse crearOrden(String username, CrearOrdenRequest request) {
        if (request == null) {
            throw new BadRequestException("La solicitud de orden es obligatoria.");
        }
        validarSolicitud(request);

        Usuario usuario = usuarios.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado: " + username));

        Orden orden = new Orden();
        orden.setUsuario(usuario);
        orden.setEstado(EstadoOrden.RECIBIDA);
        orden.setNombreContacto(request.nombreContacto().trim());
        orden.setTelefonoContacto(request.telefonoContacto().trim());
        orden.setCorreoContacto(limpiarOpcional(request.correoContacto()));
        orden.setTipoEntrega(request.tipoEntrega());
        orden.setDireccionEntrega(limpiarOpcional(request.direccionEntrega()));
        orden.setComunaEntrega(limpiarOpcional(request.comunaEntrega()));
        orden.setRegionEntrega(limpiarOpcional(request.regionEntrega()));
        orden.setComentarios(limpiarOpcional(request.comentarios()));

        BigDecimal total = BigDecimal.ZERO;
        for (OrdenItemRequest item : consolidarItems(request.items())) {
            Producto producto = productos.findByIdForUpdate(item.productoId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Producto no encontrado con id " + item.productoId()));

            if (item.cantidad() == null || item.cantidad() < 1) {
                throw new BadRequestException("La cantidad debe ser al menos 1.");
            }
            if (producto.getPrecio() == null || producto.getPrecio().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BadRequestException("El producto " + producto.getNombre() + " no tiene un precio válido.");
            }
            if (producto.getStock() == null || producto.getStock() < item.cantidad()) {
                throw new BadRequestException("Stock insuficiente para el producto " + producto.getNombre() + ".");
            }

            BigDecimal precioUnitario = producto.getPrecio();
            BigDecimal subtotal = precioUnitario.multiply(BigDecimal.valueOf(item.cantidad()));

            producto.setStock(producto.getStock() - item.cantidad());

            DetalleOrden detalle = new DetalleOrden();
            detalle.setProducto(producto);
            detalle.setProductoIdSnapshot(producto.getId());
            detalle.setCodigoProductoSnapshot(producto.getCodigo());
            detalle.setNombreProductoSnapshot(producto.getNombre());
            detalle.setCantidad(item.cantidad());
            detalle.setPrecioUnitario(precioUnitario);
            detalle.setSubtotal(subtotal);
            orden.agregarDetalle(detalle);

            total = total.add(subtotal);
        }

        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("El total de la orden debe ser mayor que cero.");
        }
        orden.setTotal(total);

        Orden guardada = ordenes.save(orden);
        guardada.setNumero(generarNumero(guardada));
        Orden persistida = ordenes.save(guardada);
        return mapear(persistida);
    }

    @Transactional(readOnly = true)
    public List<OrdenResponse> listarMias(String username) {
        return ordenes.findByUsuarioUsernameOrderByFechaCreacionDescIdDesc(username).stream()
                .map(this::mapear)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrdenResponse buscarPorId(Long id, Authentication autenticacion) {
        Orden orden = ordenes.findDetalleById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Orden no encontrada con id " + id));
        if (!esAdmin(autenticacion) && !orden.getUsuario().getUsername().equals(autenticacion.getName())) {
            throw new ForbiddenException("No tienes permisos para ver esta orden.");
        }
        return mapear(orden);
    }

    @Transactional(readOnly = true)
    public List<OrdenResponse> listarAdmin(EstadoOrden estado) {
        List<Orden> resultado = estado == null
                ? ordenes.findAllByOrderByFechaCreacionDescIdDesc()
                : ordenes.findByEstadoOrderByFechaCreacionDescIdDesc(estado);
        return resultado.stream().map(this::mapear).toList();
    }

    public OrdenResponse cambiarEstado(Long id, EstadoOrden nuevoEstado) {
        if (nuevoEstado == null) {
            throw new BadRequestException("El estado es obligatorio.");
        }
        Orden orden = ordenes.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Orden no encontrada con id " + id));

        EstadoOrden actual = orden.getEstado();
        Set<EstadoOrden> permitidos = TRANSICIONES.getOrDefault(actual, EnumSet.noneOf(EstadoOrden.class));
        if (!permitidos.contains(nuevoEstado)) {
            throw new BadRequestException("No se puede cambiar la orden de " + actual + " a " + nuevoEstado + ".");
        }

        if (nuevoEstado == EstadoOrden.CANCELADA) {
            restaurarStock(orden);
        }

        orden.setEstado(nuevoEstado);
        Orden guardada = ordenes.save(orden);
        return mapear(guardada);
    }

    private void restaurarStock(Orden orden) {
        List<DetalleOrden> detalles = orden.getDetalles();
        if (detalles == null || detalles.isEmpty()) {
            throw new BadRequestException("La orden no tiene detalles para restaurar stock.");
        }
        for (DetalleOrden detalle : detalles) {
            Long productoId = detalle.getProductoIdSnapshot() != null
                    ? detalle.getProductoIdSnapshot()
                    : (detalle.getProducto() != null ? detalle.getProducto().getId() : null);
            if (productoId == null) {
                throw new BadRequestException("El detalle de orden no tiene producto asociado.");
            }
            Producto producto = productos.findByIdForUpdate(productoId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Producto no encontrado con id " + productoId));
            if (detalle.getCantidad() == null || detalle.getCantidad() < 1) {
                throw new BadRequestException("Cantidad inválida en el detalle de la orden.");
            }
            producto.setStock((producto.getStock() == null ? 0 : producto.getStock()) + detalle.getCantidad());
        }
    }

    private boolean esAdmin(Authentication autenticacion) {
        if (autenticacion == null || autenticacion.getAuthorities() == null) {
            return false;
        }
        for (GrantedAuthority authority : autenticacion.getAuthorities()) {
            if ("ROLE_ADMIN".equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private void validarSolicitud(CrearOrdenRequest request) {
        if (request.nombreContacto() == null || request.nombreContacto().isBlank()) {
            throw new BadRequestException("El nombre de contacto es obligatorio.");
        }
        if (request.telefonoContacto() == null || request.telefonoContacto().isBlank()) {
            throw new BadRequestException("El teléfono de contacto es obligatorio.");
        }
        if (request.tipoEntrega() == null) {
            throw new BadRequestException("El tipo de entrega es obligatorio.");
        }
        if (request.items() == null || request.items().isEmpty()) {
            throw new BadRequestException("La orden debe contener al menos un producto.");
        }
        if (request.tipoEntrega() == TipoEntrega.DESPACHO
                && (request.direccionEntrega() == null || request.direccionEntrega().isBlank())) {
            throw new BadRequestException("La dirección de entrega es obligatoria para despacho.");
        }
    }

    private List<OrdenItemRequest> consolidarItems(List<OrdenItemRequest> items) {
        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        for (OrdenItemRequest item : items) {
            if (item == null || item.productoId() == null) {
                throw new BadRequestException("Cada ítem debe indicar un producto válido.");
            }
            if (item.cantidad() == null || item.cantidad() < 1) {
                throw new BadRequestException("La cantidad debe ser al menos 1.");
            }
            cantidades.merge(item.productoId(), item.cantidad(), Integer::sum);
        }
        List<OrdenItemRequest> consolidados = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : cantidades.entrySet()) {
            consolidados.add(new OrdenItemRequest(entry.getKey(), entry.getValue()));
        }
        return consolidados;
    }

    private String generarNumero(Orden orden) {
        String fecha = orden.getFechaCreacion() != null
                ? orden.getFechaCreacion().toLocalDate().format(FORMATO_FECHA_NUMERO)
                : LocalDate.now().format(FORMATO_FECHA_NUMERO);
        return "MS-" + fecha + "-" + String.format("%06d", orden.getId());
    }

    private String limpiarOpcional(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.trim();
        return limpio.isEmpty() ? null : limpio;
    }

    private OrdenResponse mapear(Orden orden) {
        List<DetalleOrdenResponse> items = orden.getDetalles().stream()
                .map(detalle -> new DetalleOrdenResponse(
                        detalle.getProductoIdSnapshot(),
                        detalle.getCodigoProductoSnapshot(),
                        detalle.getNombreProductoSnapshot(),
                        detalle.getCantidad(),
                        detalle.getPrecioUnitario(),
                        detalle.getSubtotal()))
                .toList();
        return new OrdenResponse(
                orden.getId(),
                orden.getNumero(),
                orden.getFechaCreacion(),
                orden.getEstado(),
                orden.getNombreContacto(),
                orden.getTelefonoContacto(),
                orden.getCorreoContacto(),
                orden.getTipoEntrega(),
                orden.getDireccionEntrega(),
                orden.getComunaEntrega(),
                orden.getRegionEntrega(),
                orden.getComentarios(),
                orden.getTotal(),
                items);
    }
}
