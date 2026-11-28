-- Cursos iniciais (RF01). Roda a cada subida: so insere o que falta, entao nunca desfaz uma edicao.
INSERT INTO courses (course_id, title, xp_reward)
SELECT seed.course_id, seed.title, seed.xp_reward
FROM (VALUES
    ('fundamentos-git', 'Fundamentos de Git', 50),
    ('logica-programacao', 'Logica de Programacao', 50),
    ('testes-unitarios', 'Testes Unitarios', 100),
    ('docker-essencial', 'Docker Essencial', 100),
    ('ci-cd', 'Integracao e Entrega Continuas', 150),
    ('arquitetura-software', 'Arquitetura de Software', 150),
    ('observabilidade', 'Observabilidade', 200),
    ('sistemas-distribuidos', 'Sistemas Distribuidos', 200)
) AS seed (course_id, title, xp_reward)
WHERE NOT EXISTS (SELECT 1 FROM courses c WHERE c.course_id = seed.course_id);
