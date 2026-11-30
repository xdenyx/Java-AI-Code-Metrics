from abc import ABC, abstractmethod

class MetricHandler(ABC):
    # Base handler in the Chain of Responsibility
    def __init__(self):
        self._next_handler: MetricHandler | None = None

    def set_next(self, handler: 'MetricHandler') -> 'MetricHandler':
        self._next_handler = handler
        return handler

    # Run this analyzer and pass context along the chain
    def handle(self, context: dict) -> dict:
        self.process(context)
        if self._next_handler:
            return self._next_handler.handle(context)
        return context

    @abstractmethod
    def process(self, context: dict):
        # Each handler mutates the shared context dictionary
        pass