CREATE TABLE tb_tickets (
    id UUID PRIMARY KEY,
    event_id UUID NOT NULL,
    order_id    UUID NULL,
    price DECIMAL(19, 2) NOT NULL,
    ticket_type VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL,

    CONSTRAINT fk_ticket_order FOREIGN KEY (order_id) REFERENCES tb_orders (id),
    CONSTRAINT fk_ticket_event FOREIGN KEY (event_id) REFERENCES tb_events (id)
);