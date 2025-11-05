package com.velhaguarda.dlemma.service;

import com.velhaguarda.dlemma.dto.DilemmaRequestDTO;
import com.velhaguarda.dlemma.dto.DilemmaResponseDTO;
import com.velhaguarda.dlemma.entity.Dilemma;
import com.velhaguarda.dlemma.entity.User;
import com.velhaguarda.dlemma.entity.UsersChats;
import com.velhaguarda.dlemma.mapper.DilemmaMapper;
import com.velhaguarda.dlemma.repository.DilemmaRepository;
import com.velhaguarda.dlemma.repository.UserRepository;
import com.velhaguarda.dlemma.repository.UsersChatsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DilemmaServiceTest {

    @Mock private DilemmaRepository dilemmaRepository;
    @Mock private UserRepository userRepository;
    @Mock private UsersChatsRepository usersChatsRepository;
    @Mock private DilemmaMapper dilemmaMapper;
    @InjectMocks private DilemmaService dilemmaService;

    // Dados Mock
    private User mockProfessor;
    private Dilemma mockDilemma;
    private UUID professorId = UUID.randomUUID();
    private int dilemmaId = 1;

    @BeforeEach
    void setUp() {
        mockProfessor = new User();
        mockProfessor.setId(professorId);
        mockProfessor.setName("Prof. Teste");

        mockDilemma = new Dilemma();
        mockDilemma.setIdDilemma(dilemmaId);
        mockDilemma.setTitle("Dilema Teste");
        mockDilemma.setProfessorId(professorId);
        mockDilemma.setCreatedAt(LocalDateTime.now());
    }

    /**
     * Teste 1.1 (Valor Comum)
     * Cenário: Criação de dilema com professor existente.
     * Justificativa (Caixa-Branca): Valida o "caminho feliz" completo.
     * Verifica se o código passa pelo 'findById' sem lançar exceção
     * e chama todos os métodos esperados (mappers e saves).
     */
    @Test
    void createDilemma_ShouldSucceed_WhenProfessorExists() {
        // 1. Request Esperado de entrada na API
        DilemmaRequestDTO request = new DilemmaRequestDTO("Título", professorId);
        // 2. Response Esperado de saida na API
        DilemmaResponseDTO response = new DilemmaResponseDTO(dilemmaId, "Título", professorId, mockDilemma.getCreatedAt(), false, null);

        // 3. Preparação dos Mocks
        when(dilemmaMapper.toEntity(request)).thenReturn(mockDilemma);
        when(dilemmaRepository.save(mockDilemma)).thenReturn(mockDilemma);
        when(userRepository.findById(professorId)).thenReturn(Optional.of(mockProfessor));
        when(dilemmaMapper.toResponseDTO(mockDilemma)).thenReturn(response);

        // 4. Chamada do Servico com a entrada esperada
        DilemmaResponseDTO result = dilemmaService.create(request);

        // 5. Verificação do Resultado (Caixa-Preta)
        assertNotNull(result);
        assertEquals(dilemmaId, result.getId());

        // 6. Verificação do Processo Interno (Caixa-Branca)
        verify(dilemmaMapper).toEntity(request);
        verify(dilemmaRepository).save(mockDilemma);
        verify(userRepository).findById(professorId);
        verify(usersChatsRepository).save(any(UsersChats.class));
        verify(dilemmaMapper).toResponseDTO(mockDilemma);
    }

    /**
     * Teste 1.2 (Valor de Borda)
     * Cenário: Tentar criar dilema com um 'professorId' inexistente.
     * Justificativa (Caixa-Branca): Valida o caminho de exceção '.orElseThrow()'.
     * O teste confirma a exceção ("Professor não encontrado") e
     * garante que o 'usersChatsRepository.save()' NUNCA é chamado.
     */
    @Test
    void createDilemma_ShouldThrowException_WhenProfessorNotFound() {
        // 1. Criamos um ID inexistente e formulamos a Entrada para API
        UUID idInexistente = UUID.randomUUID();
        DilemmaRequestDTO request = new DilemmaRequestDTO("Título", idInexistente);

        // 2. Preparação dos Mocks até o ponto da falha
        when(dilemmaMapper.toEntity(request)).thenReturn(mockDilemma);
        when(dilemmaRepository.save(mockDilemma)).thenReturn(mockDilemma);
        // 3. O "findById" falha (retorna vazio)
        when(userRepository.findById(idInexistente)).thenReturn(Optional.empty());

        // 4. Chamada do Servico com a entrada
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {dilemmaService.create(request);});

        // 5. Verificação do Resultado (Caixa-Preta)
        assertEquals("Professor não encontrado", exception.getMessage());
        
        //5. Verificação do Processo Interno (Caixa-Branca)
        // Verificamos que nunca chegou no "save"
        verify(usersChatsRepository, never()).save(any());
    }
}