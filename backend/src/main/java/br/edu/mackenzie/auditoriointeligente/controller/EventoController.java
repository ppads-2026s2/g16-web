package br.edu.mackenzie.auditoriointeligente.controller;

import br.edu.mackenzie.auditoriointeligente.dto.EventoRequest;
import br.edu.mackenzie.auditoriointeligente.dto.EventoResponse;
import br.edu.mackenzie.auditoriointeligente.model.Evento;
import br.edu.mackenzie.auditoriointeligente.service.EventoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/eventos")
public class EventoController {

    private final EventoService eventoService;

    public EventoController(EventoService eventoService) {
        this.eventoService = eventoService;
    }

    @GetMapping
    public List<EventoResponse> listar() {
        LocalDate hoje = LocalDate.now();
        return eventoService.listarTodos().stream()
                .map(evento -> EventoResponse.de(evento, eventoService.calcularStatusExibicao(evento, hoje)))
                .toList();
    }

    @GetMapping("/{id}")
    public EventoResponse buscar(@PathVariable Long id) {
        Evento evento = eventoService.buscarPorId(id);
        return EventoResponse.de(evento, eventoService.calcularStatusExibicao(evento, LocalDate.now()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EventoResponse criar(@RequestBody @Valid EventoRequest request) {
        Evento evento = new Evento(request.titulo(), request.dataInicio(), request.dataFim());
        evento.setDescricao(request.descricao());
        Evento salvo = eventoService.criar(evento, request.organizadorId(), request.imagemUrl());
        return EventoResponse.de(salvo, eventoService.calcularStatusExibicao(salvo, LocalDate.now()));
    }

    @PutMapping("/{id}")
    public EventoResponse atualizar(@PathVariable Long id, @RequestBody @Valid EventoRequest request) {
        Evento dados = new Evento(request.titulo(), request.dataInicio(), request.dataFim());
        dados.setDescricao(request.descricao());
        Evento atualizado = eventoService.atualizar(id, dados, request.organizadorId(),
                request.imagemUrl(), request.removerImagem());
        return EventoResponse.de(atualizado, eventoService.calcularStatusExibicao(atualizado, LocalDate.now()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Long id, @RequestParam(required = false) String motivo) {
        eventoService.excluirOuCancelar(id, motivo);
    }
}