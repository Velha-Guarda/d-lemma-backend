package com.velhaguarda.dlemma.service;

import com.velhaguarda.dlemma.dto.InviteRequestDTO;
import com.velhaguarda.dlemma.dto.InvitationResponseDTO;
import com.velhaguarda.dlemma.entity.Dilemma;
import com.velhaguarda.dlemma.entity.User;
import com.velhaguarda.dlemma.entity.UsersChats;
import com.velhaguarda.dlemma.entity.UsersChatsId;
import com.velhaguarda.dlemma.enums.InvitationStatus;
import com.velhaguarda.dlemma.repository.DilemmaRepository;
import com.velhaguarda.dlemma.repository.UserRepository;
import com.velhaguarda.dlemma.repository.UsersChatsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvitationServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private DilemmaRepository dilemmaRepository;
    @Mock
    private UsersChatsRepository usersChatsRepository;
    @Mock
    private UserService userService;

    @InjectMocks
    private InvitationService invitationService;
    
    // --- Dados Mock ---
    private User mockStudent;
    private Dilemma mockDilemma;
    private UUID studentId = UUID.randomUUID();
    private int dilemmaId = 1;

    @BeforeEach
    void setUp() {
        mockStudent = new User();
        mockStudent.setId(studentId);
        mockStudent.setName("Aluno Teste");
        mockStudent.setEmail("aluno@teste.com");

        mockDilemma = new Dilemma();
        mockDilemma.setIdDilemma(dilemmaId);
        mockDilemma.setTitle("Dilema Teste");
    }

    // --- Testes para a Unidade Lógica 'inviteUserToChat' ---
    
    @Test
    void inviteUserToChat_ShouldSucceed_WhenUserAndDilemmaExist() {
        // 1. Formulamos a entrada da API (Valor Comum)
        InviteRequestDTO request = new InviteRequestDTO(mockStudent.getEmail(), dilemmaId);
        
        // 2. Mocks (Caminho Feliz): Encontra o usuário (evita 1ª exceção)
        when(userRepository.findByEmail(mockStudent.getEmail())).thenReturn(Optional.of(mockStudent));
        // 3. Mocks (Caminho Feliz): Encontra o dilema (evita 2ª exceção)
        when(dilemmaRepository.findById(dilemmaId)).thenReturn(Optional.of(mockDilemma));

        // 4. Preparamos o Captor (para verificar o 'save' de Caixa-Branca)
        ArgumentCaptor<UsersChats> captor = ArgumentCaptor.forClass(UsersChats.class);

        // 5. Chamada do Serviço com a entrada
        invitationService.inviteUserToChat(request);

        // 6. Verificação (Caixa-Branca): 'save' foi chamado?
        verify(usersChatsRepository, times(1)).save(captor.capture());
        
        // 7. Pegamos o objeto que foi salvo
        UsersChats savedInvite = captor.getValue();
        
        // 8. Verificação (Caixa-Branca): O usuário salvo está correto?
        assertEquals(mockStudent, savedInvite.getUser());
        // 9. Verificação (Caixa-Branca): A lógica de negócio (status PENDING) está correta?
        assertEquals(InvitationStatus.PENDING, savedInvite.getInvitation());
    }

    @Test
    void inviteUserToChat_ShouldThrowException_WhenUserEmailNotFound() {
        // 1. Criamos um email inexistente (Valor de Borda)
        String emailInexistente = "fantasma@teste.com";
        // 2. Formulamos a entrada da API com o valor de borda
        InviteRequestDTO request = new InviteRequestDTO(emailInexistente, dilemmaId);

        // 3. Mocks (Roteiro de Falha): "findByEmail" falha (ativa o 1º .orElseThrow())
        when(userRepository.findByEmail(emailInexistente)).thenReturn(Optional.empty());

        // 4. Chamada do Serviço e Verificação da Exceção (Act + Assert Caixa-Preta)
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            invitationService.inviteUserToChat(request); // Esta linha DEVE falhar
        });
        
        // 5. Verificação da Mensagem de Erro
        assertEquals("Usuário não encontrado", exception.getMessage());

        // 6. Verificação do Processo Interno (Caixa-Branca): Garante que o fluxo parou
        verify(dilemmaRepository, never()).findById(any()); // Verifica se NUNCA tentou achar o dilema
        verify(usersChatsRepository, never()).save(any()); // Verifica se NUNCA salvou
    }

    @Test
    @DisplayName("[Unidade 2.1 - Valor de Borda] Deve lançar exceção se Dilema não encontrado")
    void inviteUserToChat_ShouldThrowException_WhenDilemaNotFound() {
        // 1. Criamos um ID de dilema inexistente (Valor de Borda)
        int idDilemaInexistente = 999;
        // 2. Formulamos a entrada: E-mail VÁLIDO (Valor Comum) + Dilema INVÁLIDO (Valor de Borda)
        InviteRequestDTO request = new InviteRequestDTO(mockStudent.getEmail(), idDilemaInexistente);

        // 3. Mocks (Caminho Misto): Encontra o usuário (passa pelo 1º .orElseThrow())
        when(userRepository.findByEmail(mockStudent.getEmail())).thenReturn(Optional.of(mockStudent));
        // 4. Mocks (Ponto da Falha): "findById" falha (ativa o 2º .orElseThrow())
        when(dilemmaRepository.findById(idDilemaInexistente)).thenReturn(Optional.empty());
        
        // 5. Chamada do Serviço e Verificação da Exceção (Act + Assert Caixa-Preta)
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            invitationService.inviteUserToChat(request); // Esta linha DEVE falhar
        });
        
        // 6. Verificação da Mensagem de Erro
        assertEquals("Dilema não encontrado", exception.getMessage());

        // 7. Verificação (Caixa-Branca): Garante que NADA foi salvo
        verify(usersChatsRepository, never()).save(any());
    }


    // --- Testes para a Unidade Lógica 'respondToInvitation' ---

    @Test
    void respondToInvitation_ShouldUpdateStatus_WhenInvitationExists() {
        // 1. Prepara a entrada da API (Valor Comum: o usuário responde "ACCEPTED")
        InvitationResponseDTO responseDTO = new InvitationResponseDTO();
        responseDTO.setChatId(dilemmaId);
        responseDTO.setResponse(InvitationStatus.ACCEPTED); 

        // 2. Prepara o estado "antes": Simula o convite PENDENTE no banco
        UsersChatsId invitationId = new UsersChatsId(studentId, dilemmaId);
        UsersChats pendingInvitation = new UsersChats();
        pendingInvitation.setUser(mockStudent);
        pendingInvitation.setDilemma(mockDilemma);
        pendingInvitation.setInvitation(InvitationStatus.PENDING);
        pendingInvitation.setJoinedAt(null); // (Estado inicial é nulo)

        // 3. Mocks (Caminho Feliz): Simula a refatoração (encontra usuário logado)
        when(userService.getCurrentUser()).thenReturn(mockStudent); 
        // 4. Mocks (Caminho Feliz): Encontra o convite (evita a exceção)
        when(usersChatsRepository.findById(invitationId)).thenReturn(Optional.of(pendingInvitation));

        // 5. Prepara o Captor (para verificar o 'save' de Caixa-Branca)
        ArgumentCaptor<UsersChats> captor = ArgumentCaptor.forClass(UsersChats.class);

        // 6. Chamada do Serviço com a entrada (Act)
        invitationService.respondToInvitation(responseDTO);

        // 7. Verificação (Caixa-Branca): 'save' foi chamado? (e captura o objeto)
        verify(usersChatsRepository, times(1)).save(captor.capture());
        
        // 8. Pegamos o objeto que foi salvo
        UsersChats savedInvitation = captor.getValue();
        
        // 9. Verificação (Caixa-Branca): O status foi atualizado para ACCEPTED?
        assertEquals(InvitationStatus.ACCEPTED, savedInvitation.getInvitation());
        // 10. Verificação (Caixa-Branca): A data 'joinedAt' foi preenchida?
        assertNotNull(savedInvitation.getJoinedAt());
    }

    @Test
    void respondToInvitation_ShouldThrowException_WhenInvitationNotFound() {
        // 1. Criamos um ID de convite inexistente (Valor de Borda)
        int idConviteInexistente = 999;
        UsersChatsId invitationId = new UsersChatsId(studentId, idConviteInexistente);

        // 2. Formulamos a entrada da API com o valor de borda
        InvitationResponseDTO responseDTO = new InvitationResponseDTO();
        responseDTO.setChatId(idConviteInexistente);
        
        // 3. Mocks (Caminho Misto): O usuário é encontrado (passa pela 1ª verificação)
        when(userService.getCurrentUser()).thenReturn(mockStudent);
        // 4. Mocks (Ponto da Falha): "findById" falha (ativa o .orElseThrow())
        when(usersChatsRepository.findById(invitationId)).thenReturn(Optional.empty());

        // 5. Chamada do Serviço e Verificação da Exceção (Act + Assert Caixa-Preta)
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            invitationService.respondToInvitation(responseDTO); // Esta linha DEVE falhar
        });
        
        // 6. Verificação da Mensagem de Erro
        assertEquals("Convite não encontrado.", exception.getMessage());

        // 7. Verificação (Caixa-Branca): Garante que NADA foi salvo
        verify(usersChatsRepository, never()).save(any());
    }
}