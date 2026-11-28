import pytest
from fastapi.testclient import TestClient

from app.main import app


@pytest.fixture(scope="session")
def client(tmp_path_factory):
    # Caminho inexistente: o servico treina o modelo inicial em memoria, sem depender de artefato local.
    patch = pytest.MonkeyPatch()
    patch.setenv("ML_MODEL_PATH", str(tmp_path_factory.mktemp("modelos") / "inexistente.joblib"))
    with TestClient(app) as test_client:
        yield test_client
    patch.undo()
