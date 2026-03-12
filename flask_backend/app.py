from flask import Flask, request, jsonify
from flask_cors import CORS
from models import db, User, Post, Book, TextBook, UserBook
from config import Config
import os
from werkzeug.security import generate_password_hash, check_password_hash
import jwt
from flask import request, jsonify
import datetime

def hash_if_provided(password: str | None):
    if not password:
        return None
    return generate_password_hash(password)

def create_app():
    app = Flask(__name__, instance_relative_config=True)
    app.config.from_object(Config)

    os.makedirs(app.instance_path, exist_ok=True)

    # init extensions
    db.init_app(app)
    CORS(app)

    # create tables 
    with app.app_context():
        db.create_all()

    # --- Auth (stub) ---
    @app.post("/auth/login")
    def login():
        data = request.get_json(silent=True) or {}
        email = data.get("email")
        password = data.get("password")

        user = User.query.filter_by(email=email).first()
        if user is None or user.password_hash is None:
            return jsonify({"error": "Invalid credentials"}), 401

        if not check_password_hash(user.password_hash, password):
            return jsonify({"error": "Invalid credentials"}), 401

        # Generate JWT token with long expiry (e.g., 30 days)
        payload = {
            'user_id': user.id,
            'email': user.email,
            'username': user.username,
            'exp': datetime.datetime.utcnow() + datetime.timedelta(days=30)
        }
        token = jwt.encode(payload, app.config['SECRET_KEY'], algorithm='HS256')

        return jsonify({
            "message": "ok",
            "token": token,
            "user": {
                "id": user.id,
                "email": user.email,
                "username": user.username
            }
        }), 200

    # --- Books ---
    @app.post("/books/upload")
    def upload_book():
        data = request.get_json(force=True)
        title = data.get("title")
        author = data.get("author")
        course_code = data.get("course_code")  # Only sent if "textbook" switch is on
        token = request.headers.get("Authorization", "").replace("Bearer ", "")

        if not title or not author:
            return jsonify({"error": "title and author required"}), 400

        # Authenticate user from token (decode JWT)
        user = None
        try:
            payload = jwt.decode(token, app.config['SECRET_KEY'], algorithms=['HS256'])
            user_id = payload["user_id"]
            user = User.query.get(user_id)
        except Exception:
            return jsonify({"error": "Authentication error"}), 401

        if not user:
            return jsonify({"error": "User not found"}), 404

        # 1. Find or create Book
        book = Book.query.filter_by(title=title, author=author).first()
        if not book:
            book = Book(title=title, author=author)
            db.session.add(book)
            db.session.commit()

        # 2. Link user ↔ book (UserBook)
        link = UserBook.query.filter_by(user_id=user.id, book_id=book.id).first()
        if not link:
            link = UserBook(user_id=user.id, book_id=book.id)
            db.session.add(link)

        # 3. If course_code is present, handle TextBook
        tb_id = None
        if course_code:
            tb = TextBook.query.filter_by(id=book.id).first()
            if not tb:
                tb = TextBook(id=book.id, course_code=course_code)
                db.session.add(tb)
            else:
                tb.course_code = course_code
            tb_id = tb.id

        db.session.commit()

        return jsonify({
            "success": True,
            "book": {
                "id": book.id,
                "title": book.title,
                "author": book.author
            },
            "textbook": {
                "id": tb_id,
                "course_code": course_code
            } if course_code else None
        }), 201
    # --- Posts ---
    @app.get("/posts")
    def list_posts():
        posts = Post.query.order_by(Post.created_at.desc()).all()
        return jsonify([p.to_dict() for p in posts]), 200

    @app.post("/posts")
    def create_post():
        data = request.get_json(force=True)
        title = data.get("title")
        content = data.get("content")
        if not title or not content:
            return jsonify({"error": "title and content required"}), 400
        post = Post(title=title, content=content)
        db.session.add(post)
        db.session.commit()
        return jsonify(post.to_dict()), 201

    @app.get("/posts/<int:post_id>")
    def get_post(post_id):
        post = Post.query.get_or_404(post_id)
        return jsonify(post.to_dict()), 200

    @app.patch("/posts/<int:post_id>")
    def update_post(post_id):
        post = Post.query.get_or_404(post_id)
        data = request.get_json(force=True)
        if "title" in data: post.title = data["title"]
        if "content" in data: post.content = data["content"]
        db.session.commit()
        return jsonify(post.to_dict()), 200

    @app.delete("/posts/<int:post_id>")
    def delete_post(post_id):
        post = Post.query.get_or_404(post_id)
        db.session.delete(post)
        db.session.commit()
        return "", 204
    
    @app.post("/auth/register")
    def register():
        data = request.get_json() or {}
        email = data.get("email")
        username = data.get("username")
        password = data.get("password")

        # Validate input
        if not email or not username:
            return jsonify({"error": "email, username and passwordrequired"}), 400

        if User.query.filter_by(email=email).first():
            return jsonify({"error": "email already taken"}), 409

        if User.query.filter_by(username=username).first():
            return jsonify({"error": "username already taken"}), 409

        password_hash = None
        if password:
            password_hash = generate_password_hash(password)

        user = User(
            email=email,
            username=username,
            password_hash=password_hash
        )
        db.session.add(user)
        db.session.commit()

        return jsonify({
            "message": "user created",
            "user": {
                "id": user.id,
                "email": user.email,
                "username": user.username,
                "has_password": password_hash is not None
            }
        }), 201


    return app

app = create_app()

if __name__ == "__main__":
    app.run(debug=True)
