package com.qualiapproche.contexte.messagerie;

import com.qualiapproche.common.messagerie.AbstractMessageSortant;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "pip_message_sortant")
public class MessageSortantPIP extends AbstractMessageSortant {
}
