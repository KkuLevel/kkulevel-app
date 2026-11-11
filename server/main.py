from fastapi import FastAPI

app = FastAPI()


@app.get("/")
def root():
    return {"msg": "kkulevel server ok"}
