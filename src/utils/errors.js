export class AppError extends Error {
    constructor(statusCode, message) {
        super(message);
        this.statusCode = statusCode;
    }
}

export class ValidationError extends AppError {
    constructor(message) {
        super(400, message);
    }
}

export class UnauthorizedError extends AppError {
    constructor(message) {
        super(401, message);
    }
}

export class ForbiddenError extends AppError {
    constructor(message) {
        super(403, message);
    }
}

export class NotFoundError extends AppError {
    constructor(message) {
        super(404, message);
    }
}

export class ConflictError extends AppError {
    constructor(message) {
        super(409, message);
    }
}
